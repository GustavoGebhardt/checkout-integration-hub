package dev.gustavogebhardt.hub.messaging.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;
import static org.mockito.Mockito.when;

import dev.gustavogebhardt.hub.commerce.internal.CommerceService;
import dev.gustavogebhardt.hub.ingestion.internal.WebhookService;
import dev.gustavogebhardt.hub.messaging.EventDirectory;
import dev.gustavogebhardt.hub.messaging.Outbox;
import dev.gustavogebhardt.hub.shared.ApiException;
import dev.gustavogebhardt.hub.shared.WebhookSignatures;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import software.amazon.awssdk.services.sqs.model.Message;

/** Failure and concurrency scenarios against a real PostgreSQL. The queue is a mock, so each test decides what is delivered. */
@SpringBootTest
@ActiveProfiles("demo")
@Testcontainers
class ReliabilityIT {

    @Container
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16-alpine");

    @MockitoBean
    SqsEventQueue queue;

    @Autowired
    CommerceService commerce;
    @Autowired
    WebhookService webhooks;
    @Autowired
    Outbox outbox;
    @Autowired
    EventConsumer consumer;
    @Autowired
    EventLifecycle lifecycle;
    @Autowired
    EventDirectory directory;
    @Autowired
    JdbcTemplate jdbc;

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        // Nothing listens there: these tests deliver the webhooks themselves.
        registry.add("hub.public-base-url", () -> "http://localhost:1");
        registry.add("hub.processing.poll-interval-ms", () -> "3600000");
        registry.add("hub.processing.base-delay-seconds", () -> "0");
    }

    @Test
    void concurrentDeliveriesOfOneWebhookAreProcessedOnce() throws Exception {
        String code = checkout("PIX", null, "SUCCESS");
        String body = webhook("payment.paid", code);
        String signature = sign(body);

        List<WebhookService.WebhookAck> acks = inParallel(() -> webhooks.acceptSandbox(body, signature, null));

        assertThat(acks).extracting(WebhookService.WebhookAck::status)
                .containsOnlyOnce("PROCESSED")
                .containsOnly("PROCESSED", "DUPLICATE");
        assertThat(orderStatus(code)).isEqualTo("PAID");
        assertThat(count("SELECT count(*) FROM integration_events WHERE correlation_id = ?", code)).isEqualTo(1);
        assertThat(count("SELECT count(*) FROM webhook_receipts WHERE status = 'PROCESSED' AND payload = ?", body)).isEqualTo(1);
    }

    @Test
    void aSandboxEventCannotConfirmAPaymentFromAnotherProvider() {
        String code = checkout("PIX", null, "SUCCESS");
        jdbc.update("UPDATE payments SET provider = 'stripe' WHERE order_id = (SELECT id FROM orders WHERE public_code = ?)", code);
        String body = webhook("payment.paid", code);

        assertThatThrownBy(() -> webhooks.acceptSandbox(body, sign(body), null)).isInstanceOf(ApiException.class);
        assertThat(orderStatus(code)).isEqualTo("PENDING");
    }

    @Test
    void aDeclinedCardIsStoredAsFailedEvenIfItsWebhookIsLost() {
        String code = checkout("CARD", "sbx1.visa.0002.no.abc12345", "SUCCESS");

        assertThat(orderStatus(code)).isEqualTo("FAILED");
    }

    @Test
    void retriesFinishThePurchaseWithoutRepeatingSideEffects() {
        String code = paidOrder("TRANSIENT_FAILURE");
        String key = eventKey(code);

        deliver(key);
        assertThat(eventStatus(key)).isEqualTo("RETRYING");
        assertThat(count("SELECT count(*) FROM invoices WHERE number LIKE '%' || ?", code)).isEqualTo(1);
        assertThat(count("SELECT count(*) FROM notifications WHERE event_key = ?", key)).isZero();

        deliver(key);
        deliver(key);
        deliver(key);

        assertThat(eventStatus(key)).isEqualTo("PROCESSED");
        assertThat(count("SELECT count(*) FROM invoices WHERE number LIKE '%' || ?", code)).isEqualTo(1);
        assertThat(count("SELECT count(*) FROM notifications WHERE event_key = ?", key)).isEqualTo(1);
        assertThat(attemptStatuses(key)).containsExactly("FAILED", "FAILED", "SUCCEEDED");
    }

    @Test
    void aDatabaseErrorInsideAStepStillConsumesAnAttempt() {
        String key = "payment.paid:" + UUID.randomUUID();
        // No such order, so the invoice insert breaks its foreign key.
        outbox.enqueue(key, "payment.paid", """
                {"orderId":"%s","publicCode":"GHOST","name":"Nina","email":"nina@example.com","amountCents":1,"currency":"BRL"}
                """.formatted(UUID.randomUUID()), "GHOST");

        for (int delivery = 0; delivery < 5; delivery++) {
            deliver(key);
        }

        assertThat(eventStatus(key)).isEqualTo("DEAD");
        assertThat(attemptStatuses(key)).hasSize(5).containsOnly("FAILED");
    }

    @Test
    void onlyOneConsumerGetsTheEvent() throws Exception {
        String key = enqueueLead();

        List<Delivery> deliveries = inParallel(() -> lifecycle.claim(key));

        assertThat(deliveries).filteredOn(Delivery.Process.class::isInstance).hasSize(1);
        assertThat(deliveries).filteredOn(Delivery.Defer.class::isInstance).hasSize(deliveries.size() - 1);
        assertThat(attemptStatuses(key)).hasSize(1);
    }

    @Test
    void anEventIsRecoveredWhenItsConsumerDies() {
        String key = enqueueLead();
        Delivery.Process lost = (Delivery.Process) lifecycle.claim(key);
        jdbc.update("UPDATE outbox_messages SET status = 'PUBLISHED' WHERE event_key = ?", key);
        jdbc.update("UPDATE integration_events SET updated_at = now() - interval '10 minutes' WHERE event_key = ?", key);

        lifecycle.recoverStalled();

        // The scheduled recovery may have taken the row first.
        await().atMost(Duration.ofSeconds(5)).until(() -> "RETRYING".equals(eventStatus(key)));
        assertThat(outboxStatus(key)).isEqualTo("PENDING");
        assertThat(attemptStatuses(key)).containsExactly("FAILED");

        lifecycle.succeed(key, lost);
        assertThat(eventStatus(key)).as("late result of the lost consumer").isEqualTo("RETRYING");

        deliver(key);
        assertThat(eventStatus(key)).isEqualTo("PROCESSED");
    }

    @Test
    void manualRetryWaitsForTheCommitBeforePublishing() {
        String key = eventKey(paidOrder("PERMANENT_FAILURE"));
        for (int delivery = 0; delivery < 5; delivery++) {
            deliver(key);
        }
        assertThat(eventStatus(key)).isEqualTo("DEAD");
        jdbc.update("UPDATE outbox_messages SET status = 'PUBLISHED' WHERE event_key = ?", key);
        UUID id = jdbc.queryForObject("SELECT id FROM integration_events WHERE event_key = ?", UUID.class, key);

        assertThat(directory.retry(id).status()).isEqualTo("QUEUED");
        assertThat(outboxStatus(key)).isEqualTo("PENDING");
        assertThatThrownBy(() -> directory.retry(id)).isInstanceOf(ApiException.class);

        deliver(key);
        List<EventDirectory.AttemptView> timeline = directory.detail(id).attempts();
        assertThat(timeline).extracting(EventDirectory.AttemptView::attemptNumber).containsExactly(1, 2, 3, 4, 5, 1);
        assertThat(eventStatus(key)).as("a replay delivers what had stopped").isEqualTo("PROCESSED");
    }

    private String checkout(String method, String token, String scenario) {
        return commerce.checkout(new CommerceService.CheckoutCommand(
                "Nina Alves", "nina@example.com", null, method, token, scenario)).publicCode();
    }

    private String paidOrder(String scenario) {
        String code = checkout("PIX", null, scenario);
        String body = webhook("payment.paid", code);
        webhooks.acceptSandbox(body, sign(body), null);
        return code;
    }

    private String enqueueLead() {
        String key = "lead.captured:" + UUID.randomUUID();
        outbox.enqueue(key, "lead.captured", "{\"name\":\"Nina\",\"email\":\"nina@example.com\"}", null);
        return key;
    }

    private String webhook(String type, String code) {
        String providerRef = jdbc.queryForObject("""
                SELECT p.provider_ref FROM payments p JOIN orders o ON o.id = p.order_id WHERE o.public_code = ?
                """, String.class, code);
        return "{\"id\":\"evt_%s\",\"type\":\"%s\",\"providerRef\":\"%s\"}".formatted(UUID.randomUUID(), type, providerRef);
    }

    private static String sign(String body) {
        return "sha256=" + WebhookSignatures.hmacSha256Hex("local-demo-only-webhook-secret", body);
    }

    private void deliver(String key) {
        when(queue.receive()).thenReturn(List.of(Message.builder()
                .messageId(UUID.randomUUID().toString())
                .receiptHandle("receipt")
                .body("{\"eventKey\":\"" + key + "\"}")
                .build()));
        consumer.poll();
    }

    private static <T> List<T> inParallel(Callable<T> action) throws Exception {
        int threads = 6;
        CyclicBarrier start = new CyclicBarrier(threads);
        try (var pool = Executors.newFixedThreadPool(threads)) {
            List<Future<T>> results = IntStream.range(0, threads)
                    .mapToObj(_ -> pool.submit(() -> {
                        start.await();
                        return action.call();
                    }))
                    .toList();
            List<T> values = new ArrayList<>();
            for (Future<T> result : results) {
                values.add(result.get());
            }
            return values;
        }
    }

    private String eventKey(String code) {
        return text("SELECT event_key FROM integration_events WHERE correlation_id = ?", code);
    }

    private String eventStatus(String key) {
        return text("SELECT status FROM integration_events WHERE event_key = ?", key);
    }

    private String outboxStatus(String key) {
        return text("SELECT status FROM outbox_messages WHERE event_key = ?", key);
    }

    private String orderStatus(String code) {
        return text("SELECT status FROM orders WHERE public_code = ?", code);
    }

    private List<String> attemptStatuses(String key) {
        return jdbc.queryForList("""
                SELECT a.status FROM integration_attempts a JOIN integration_events e ON e.id = a.event_id
                WHERE e.event_key = ? ORDER BY a.started_at
                """, String.class, key);
    }

    private String text(String sql, String argument) {
        return jdbc.queryForObject(sql, String.class, argument);
    }

    private long count(String sql, String argument) {
        return jdbc.queryForObject(sql, Long.class, argument);
    }
}
