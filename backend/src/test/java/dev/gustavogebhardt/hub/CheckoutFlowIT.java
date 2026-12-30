package dev.gustavogebhardt.hub;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import dev.gustavogebhardt.hub.shared.WebhookSignatures;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.localstack.LocalStackContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;
import tools.jackson.databind.JsonNode;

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

    @Autowired
    JdbcTemplate jdbc;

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

        String providerRef = jdbc.queryForObject(
                "SELECT p.provider_ref FROM payments p JOIN orders o ON o.id = p.order_id WHERE o.public_code = ?", String.class, code);
        String payload = "{\"id\":\"evt_dup_1\",\"type\":\"payment.failed\",\"providerRef\":\"" + providerRef + "\"}";
        assertThat(postSigned(client, payload).get("status").asString()).isEqualTo("PROCESSED");
        assertThat(postSigned(client, payload).get("duplicate").asBoolean()).isTrue();
        JsonNode afterLateFailure = client.get().uri("/api/checkout/" + code).retrieve().body(JsonNode.class);
        assertThat(afterLateFailure.get("orderStatus").asString()).isEqualTo("PAID");
        assertThat(afterLateFailure.get("paymentStatus").asString()).isEqualTo("PAID");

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

        // The demo traffic leaves one purchase stopped at the CRM. Replaying it goes through the real queue.
        JsonNode stopped = await().atMost(Duration.ofSeconds(25))
                .until(() -> timeline(client, jwt).get("stopped"), found -> found.size() == 1);
        assertThat(stopped.get(0).get("failedStep").asString()).isEqualTo("CRM");
        client.post().uri("/api/dashboard/events/" + stopped.get(0).get("id").asString() + "/retry")
                .header("Authorization", "Bearer " + jwt).retrieve().toBodilessEntity();
        await().atMost(Duration.ofSeconds(25)).untilAsserted(() -> assertThat(timeline(client, jwt).get("stopped")).isEmpty());

        await().atMost(Duration.ofSeconds(25)).untilAsserted(() -> assertThat(jdbc.queryForList("""
                SELECT e.status || ':' || a.status FROM integration_events e
                JOIN integration_attempts a ON a.event_id = e.id WHERE e.correlation_id = ?
                """, String.class, code)).containsExactly("PROCESSED:SUCCEEDED"));
    }

    private static JsonNode timeline(RestClient client, String jwt) {
        return client.get().uri("/api/dashboard/timeline").header("Authorization", "Bearer " + jwt).retrieve().body(JsonNode.class);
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

    private JsonNode postSigned(RestClient client, String payload) {
        return client.post().uri("/api/webhooks/sandbox")
                .contentType(MediaType.APPLICATION_JSON)
                .header("X-Hub-Signature", "sha256=" + WebhookSignatures.hmacSha256Hex("local-demo-only-webhook-secret", payload))
                .body(payload)
                .retrieve()
                .body(JsonNode.class);
    }
}
