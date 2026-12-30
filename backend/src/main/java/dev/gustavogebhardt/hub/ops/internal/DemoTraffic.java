package dev.gustavogebhardt.hub.ops.internal;

import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/**
 * Keeps the last seven days of the demo busy, so a visitor finds a working day whenever they come. The people
 * are fictional. Each hour is generated from its own number: running again writes the same rows, and the
 * unique keys make that a no-op.
 *
 * <p>One purchase a day, at eight in the morning, stops at the CRM. Its payload has nothing wrong, so
 * replaying it from the dashboard goes through the real queue and delivers it.
 */
@Component
@ConditionalOnProperty(name = "hub.demo-seed", havingValue = "true")
public class DemoTraffic {

    private static final ZoneId ZONE = ZoneId.of("America/Sao_Paulo");
    private static final Duration HISTORY = Duration.ofDays(7);
    private static final int STOPPED_HOUR = 8;
    private static final int MAX_ATTEMPTS = 5;
    private static final int[] EVENTS_BY_HOUR =
            {6, 4, 3, 3, 3, 4, 6, 8, 9, 9, 8, 9, 12, 11, 10, 9, 10, 11, 13, 16, 18, 17, 13, 9};
    private static final List<String> FIRST_NAMES = List.of(
            "Marina", "Lia", "Caio", "Helena", "Rafael", "Otávio", "Sofia", "Diego", "Beatriz", "André",
            "Paula", "Lucas", "Camila", "Felipe", "Juliana", "Clara", "Hugo", "Nina", "Pedro", "Teresa",
            "Bruno", "Lívia", "Vítor", "Renata", "Igor", "Alice", "Murilo", "Elisa", "Davi", "Laura");
    private static final List<String> LAST_NAMES = List.of(
            "Lopes", "Monteiro", "Ribeiro", "Prado", "Nunes", "Barros", "Amaral", "Farias", "Couto", "Valente",
            "Meireles", "Teixeira", "Duarte", "Rocha", "Castro", "Nogueira", "Martins", "Campos", "Lima");

    private final JdbcTemplate jdbc;
    private final JsonMapper jsonMapper;
    private final Clock clock;
    private Instant filledUntil;

    public DemoTraffic(JdbcTemplate jdbc, JsonMapper jsonMapper, Clock clock) {
        this.jdbc = jdbc;
        this.jsonMapper = jsonMapper;
        this.clock = clock;
    }

    @Scheduled(fixedDelay = 30_000)
    @Transactional
    public void fill() {
        // A little behind, so that no generated delivery ends in the future.
        Instant until = clock.instant().minusSeconds(60);
        Instant from = filledUntil == null ? until.minus(HISTORY) : filledUntil;
        for (Instant hour = from.truncatedTo(ChronoUnit.HOURS); !hour.isAfter(until); hour = hour.plus(1, ChronoUnit.HOURS)) {
            fillHour(hour, from, until);
        }
        filledUntil = until;
    }

    private void fillHour(Instant hour, Instant from, Instant until) {
        long hourNumber = hour.getEpochSecond() / 3600;
        int localHour = hour.atZone(ZONE).getHour();
        Random random = new Random(hourNumber * 7919);
        int count = EVENTS_BY_HOUR[localHour] + random.nextInt(3) - 1;
        for (int index = 0; index < count; index++) {
            // Drawn even when skipped, so the rest of the hour does not depend on when this runs.
            Sample sample = sample(hourNumber + "-" + index, random, localHour);
            Instant at = hour.plusSeconds(sample.second());
            if (at.isAfter(from) && !at.isAfter(until)) {
                insert(sample, at);
            }
        }
    }

    private static Sample sample(String key, Random random, int localHour) {
        boolean stopped = localHour == STOPPED_HOUR && key.endsWith("-0");
        String first = stopped ? "Marina" : FIRST_NAMES.get(random.nextInt(FIRST_NAMES.size()));
        String last = stopped ? "Lopes" : LAST_NAMES.get(random.nextInt(LAST_NAMES.size()));
        boolean purchase = random.nextInt(100) < 55 || stopped;
        String method = random.nextInt(100) < 55 || stopped ? "CARD" : "PIX";
        int attempts = stopped ? MAX_ATTEMPTS : random.nextInt(100) < 92 ? 1 : 2 + random.nextInt(2);
        int second = stopped ? 45 * 60 : random.nextInt(3600);
        // A busier hour has a longer queue, so its deliveries take longer.
        int durationMs = (300 + EVENTS_BY_HOUR[localHour] * 150) * (60 + random.nextInt(80)) / 100;
        return new Sample(key, first + " " + last, purchase, method, attempts, stopped, second, durationMs);
    }

    private void insert(Sample sample, Instant at) {
        String email = Normalizer.normalize(sample.name(), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").toLowerCase().replace(' ', '.') + "@example.com";
        UUID subjectId = id("subject", sample);
        String eventType = sample.purchase() ? "payment.paid" : "lead.captured";
        String code = sample.purchase() ? "D" + Integer.toString(Math.abs(sample.key().hashCode()), 36).toUpperCase() : null;
        String payload = sample.purchase()
                ? json(Map.of("orderId", subjectId, "publicCode", code, "name", sample.name(), "email", email,
                        "amountCents", 49700, "currency", "BRL", "method", sample.method(), "demoScenario", "SUCCESS"))
                : json(Map.of("leadId", subjectId, "name", sample.name(), "email", email, "demoScenario", "SUCCESS"));

        if (sample.purchase()) {
            insertOrder(sample, subjectId, code, email, at);
        } else {
            jdbc.update("""
                    INSERT INTO leads (id, name, email, source, consent, created_at)
                    VALUES (?, ?, ?, 'sales-page', TRUE, ?) ON CONFLICT DO NOTHING
                    """, subjectId, sample.name(), email, utc(at));
        }

        UUID eventId = id("event", sample);
        String error = sample.stopped() ? "O CRM respondeu 503 Service Unavailable." : "O servidor de e-mail não respondeu.";
        Instant finished = sample.attemptEnd(at, sample.attempts());
        int inserted = jdbc.update("""
                INSERT INTO integration_events (id, event_key, event_type, status, payload, correlation_id, attempt_count,
                    max_attempts, last_error, failed_step, created_at, updated_at, completed_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?) ON CONFLICT DO NOTHING
                """, eventId, "demo:" + eventType + ":" + sample.key(), eventType, sample.stopped() ? "DEAD" : "PROCESSED", payload,
                sample.purchase() ? code : subjectId.toString(), sample.attempts(), MAX_ATTEMPTS,
                sample.stopped() ? error : null, sample.stopped() ? "CRM" : null, utc(at), utc(finished), utc(finished));
        if (inserted == 0) {
            return;
        }
        for (int attempt = 1; attempt <= sample.attempts(); attempt++) {
            boolean succeeded = attempt == sample.attempts() && !sample.stopped();
            jdbc.update("""
                    INSERT INTO integration_attempts (id, event_id, attempt_number, status, error_message, started_at, finished_at)
                    VALUES (?, ?, ?, ?, ?, ?, ?)
                    """, id("attempt" + attempt, sample), eventId, attempt, succeeded ? "SUCCEEDED" : "FAILED",
                    succeeded ? null : error, utc(sample.attemptStart(at, attempt)), utc(sample.attemptEnd(at, attempt)));
        }
        if (sample.stopped()) {
            settleOlderStops(eventId);
        }
    }

    private void insertOrder(Sample sample, UUID orderId, String code, String email, Instant at) {
        jdbc.update("""
                INSERT INTO orders (id, public_code, offer_id, customer_name, customer_email, amount_cents, currency, status,
                    payment_method, demo_scenario, created_at, paid_at)
                SELECT ?, ?, id, ?, ?, price_cents, currency, 'PAID', ?, 'SUCCESS', ?, ? FROM offers WHERE active LIMIT 1
                ON CONFLICT DO NOTHING
                """, orderId, code, sample.name(), email, sample.method(), utc(at.minusSeconds(8)), utc(at));
        jdbc.update("""
                INSERT INTO payments (id, order_id, provider, provider_ref, method, status, amount_cents, created_at, updated_at)
                SELECT ?, id, 'sandbox', ?, payment_method, 'PAID', amount_cents, created_at, paid_at FROM orders WHERE id = ?
                ON CONFLICT DO NOTHING
                """, id("payment", sample), "demo_" + sample.key(), orderId);
    }

    /** Replays yesterday's stopped purchase if nobody did, so the demo never piles them up. */
    private void settleOlderStops(UUID newest) {
        jdbc.update("""
                INSERT INTO integration_attempts (id, event_id, attempt_number, status, started_at, finished_at)
                SELECT gen_random_uuid(), id, 1, 'SUCCEEDED', completed_at + INTERVAL '20 minutes', completed_at + INTERVAL '20 minutes 2 seconds'
                FROM integration_events WHERE status = 'DEAD' AND event_key LIKE 'demo:%' AND id <> ?
                """, newest);
        jdbc.update("""
                UPDATE integration_events SET status = 'PROCESSED', last_error = NULL, failed_step = NULL, attempt_count = 1,
                    completed_at = completed_at + INTERVAL '20 minutes 2 seconds'
                WHERE status = 'DEAD' AND event_key LIKE 'demo:%' AND id <> ?
                """, newest);
    }

    private String json(Map<String, Object> payload) {
        return jsonMapper.writeValueAsString(payload);
    }

    private static UUID id(String kind, Sample sample) {
        return UUID.nameUUIDFromBytes(("demo:" + kind + ":" + sample.key()).getBytes(StandardCharsets.UTF_8));
    }

    private static OffsetDateTime utc(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }

    private record Sample(String key, String name, boolean purchase, String method, int attempts, boolean stopped, int second, int durationMs) {

        /** Follows the real backoff: two seconds after the first failure, then four, then eight. */
        Instant attemptStart(Instant at, int attempt) {
            return at.plusMillis((attempt - 1L) * durationMs).plusSeconds((1L << attempt) - 2);
        }

        Instant attemptEnd(Instant at, int attempt) {
            return attemptStart(at, attempt).plusMillis(durationMs);
        }
    }
}
