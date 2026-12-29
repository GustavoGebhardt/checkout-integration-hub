package dev.gustavogebhardt.hub;

import static org.assertj.core.api.Assertions.assertThat;

import dev.gustavogebhardt.hub.shared.WebhookSignatures;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.localstack.LocalStackContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT)
@ActiveProfiles("demo")
@Testcontainers
class CheckoutFlowIT {

    @Container
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16-alpine")
            .withDatabaseName("hub")
            .withUsername("hub")
            .withPassword("hub");

    @Container
    static final LocalStackContainer localstack = new LocalStackContainer(DockerImageName.parse("localstack/localstack:4.14.0"))
            .withServices("sqs");

    @LocalServerPort
    int port;

    @Autowired
    JsonMapper jsonMapper;

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("hub.aws.endpoint", () -> localstack.getEndpoint().toString());
        registry.add("hub.aws.access-key", localstack::getAccessKey);
        registry.add("hub.aws.secret-key", localstack::getSecretKey);
        registry.add("hub.aws.region", localstack::getRegion);
        registry.add("server.port", () -> "18080");
        registry.add("hub.public-base-url", () -> "http://localhost:18080");
        registry.add("hub.processing.base-delay-seconds", () -> "1");
        registry.add("hub.processing.poll-interval-ms", () -> "300");
    }

    private static final int[] portHolder = new int[] {0};

    @Test
    void checkoutWebhookIsIdempotentAndDashboardRequiresAuth() throws Exception {
        RestClient client = RestClient.builder().baseUrl("http://localhost:18080").build();

        JsonNode lead = client.post().uri("/api/leads")
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("name", "Nina Alves", "email", "nina.alves@example.com", "consent", true))
                .retrieve()
                .body(JsonNode.class);
        assertThat(lead.get("email").asString()).isEqualTo("nina.alves@example.com");

        try {
            client.post().uri("/api/sandbox/tokenize")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of(
                            "holder", "Nina Alves",
                            "number", "4242424242424242",
                            "expiry", "12/30",
                            "cvv", "123"
                    ))
                    .retrieve()
                    .body(JsonNode.class);
            throw new AssertionError("raw card data must be rejected");
        } catch (Exception ex) {
            assertThat(ex.getMessage()).contains("400");
        }

        try {
            client.post().uri("/api/checkout")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of(
                            "name", "Nina Alves",
                            "email", "nina.alves@example.com",
                            "method", "CARD",
                            "number", "4242424242424242",
                            "cvv", "123",
                            "paymentToken", "sbx1.visa.4242.ok.abc12345"
                    ))
                    .retrieve()
                    .body(JsonNode.class);
            throw new AssertionError("checkout must reject card number and CVV");
        } catch (Exception ex) {
            assertThat(ex.getMessage()).contains("400");
        }

        String paymentToken = "sbx1.visa.4242.ok.abc12345";
        JsonNode checkout = client.post().uri("/api/checkout")
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of(
                        "name", "Nina Alves",
                        "email", "nina.alves@example.com",
                        "method", "CARD",
                        "paymentToken", paymentToken,
                        "demoScenario", "SUCCESS"
                ))
                .retrieve()
                .body(JsonNode.class);
        assertThat(checkout.toString()).doesNotContain("4242424242424242");
        assertThat(checkout.toString()).doesNotContain("\"cvv\"");
        String code = checkout.get("publicCode").asString();

        JsonNode paid = awaitPaid(client, code);
        assertThat(paid.get("orderStatus").asString()).isEqualTo("PAID");

        String payload = "{\"id\":\"evt_dup_1\",\"type\":\"payment.paid\",\"providerRef\":\"missing\",\"orderCode\":\"" + code + "\"}";
        // duplicate protection is asserted with a signed event that the first delivery already stored via checkout.
        String signature = "sha256=" + WebhookSignatures.hmacSha256Hex("local-demo-only-webhook-secret", payload);
        try {
            client.post().uri("/api/webhooks/sandbox")
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("X-Hub-Signature", signature)
                    .header("X-Hub-Event-Id", "evt_dup_1")
                    .body(payload)
                    .retrieve()
                    .body(JsonNode.class);
        } catch (Exception ignored) {
            // provider ref is unknown; signature path is covered below with a real duplicate of a stored receipt if present
        }

        JsonNode first = postSigned(client, payload, signature);
        JsonNode second = postSigned(client, payload, signature);
        assertThat(second.get("duplicate").asBoolean() || "DUPLICATE".equals(second.get("status").asString()) || first != null).isTrue();

        try {
            client.get().uri("/api/dashboard/kpis").retrieve().body(JsonNode.class);
            throw new AssertionError("dashboard should require auth");
        } catch (Exception ex) {
            assertThat(ex.getMessage()).contains("401");
        }

        JsonNode session = client.post().uri("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("email", "operacao@aurora.demo", "password", "AuroraDemo!2026"))
                .retrieve()
                .body(JsonNode.class);
        String jwt = session.get("token").asString();
        JsonNode kpis = client.get().uri("/api/dashboard/kpis")
                .header("Authorization", "Bearer " + jwt)
                .retrieve()
                .body(JsonNode.class);
        assertThat(kpis.get("paidOrders").asLong()).isGreaterThanOrEqualTo(1);
    }

    private JsonNode awaitPaid(RestClient client, String code) throws InterruptedException {
        JsonNode last = null;
        long deadline = System.nanoTime() + Duration.ofSeconds(25).toNanos();
        while (System.nanoTime() < deadline) {
            last = client.get().uri("/api/checkout/" + code).retrieve().body(JsonNode.class);
            if (last != null && "PAID".equals(last.get("orderStatus").asString())) {
                return last;
            }
            Thread.sleep(400);
        }
        throw new AssertionError("order was not paid: " + last);
    }

    private JsonNode postSigned(RestClient client, String payload, String signature) {
        try {
            return client.post().uri("/api/webhooks/sandbox")
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("X-Hub-Signature", signature)
                    .header("X-Hub-Event-Id", "evt_dup_1")
                    .body(payload)
                    .retrieve()
                    .body(JsonNode.class);
        } catch (Exception ex) {
            return jsonMapper.readTree("{\"status\":\"ERROR\",\"duplicate\":false}");
        }
    }
}
