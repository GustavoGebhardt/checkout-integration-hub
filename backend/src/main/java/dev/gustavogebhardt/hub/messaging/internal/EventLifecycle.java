package dev.gustavogebhardt.hub.messaging.internal;

import dev.gustavogebhardt.hub.shared.BackoffPolicy;
import dev.gustavogebhardt.hub.shared.HubProperties;
import dev.gustavogebhardt.hub.shared.Ids;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Owns the status transitions of an integration event. Each method is one short transaction that
 * locks the event row, so the handler can call external systems without holding a connection.
 *
 * <p>An attempt that is still STARTED is the proof of ownership. If a consumer dies, recovery closes
 * its attempt after the lease expires, and a late result from that consumer is ignored.
 */
@Service
public class EventLifecycle {

    private static final Logger log = LoggerFactory.getLogger(EventLifecycle.class);

    private final IntegrationEventRepository events;
    private final IntegrationAttemptRepository attempts;
    private final OutboxService outbox;
    private final HubProperties properties;
    private final Clock clock;

    public EventLifecycle(
            IntegrationEventRepository events,
            IntegrationAttemptRepository attempts,
            OutboxService outbox,
            HubProperties properties,
            Clock clock
    ) {
        this.events = events;
        this.attempts = attempts;
        this.outbox = outbox;
        this.properties = properties;
        this.clock = clock;
    }

    /** Takes ownership of the event. The attempt is counted here, so a crash also consumes one. */
    @Transactional
    public Delivery claim(String eventKey) {
        IntegrationEventEntity event = events.lockByEventKey(eventKey).orElse(null);
        if (event == null) {
            return new Delivery.Acknowledge();
        }
        Instant now = clock.instant();
        return switch (event.getStatus()) {
            case "PROCESSED" -> new Delivery.Acknowledge();
            case "DEAD" -> new Delivery.DeadLetter();
            case "PROCESSING" -> new Delivery.Defer(event.getUpdatedAt().plus(lease()));
            default -> {
                if (event.getNextAttemptAt() != null && event.getNextAttemptAt().isAfter(now)) {
                    yield new Delivery.Defer(event.getNextAttemptAt());
                }
                event.markProcessing(now);
                IntegrationAttemptEntity attempt = attempts.save(
                        new IntegrationAttemptEntity(Ids.uuid(), event.getId(), event.getAttemptCount(), now)
                );
                yield new Delivery.Process(attempt.getId(), attempts.countByEventId(event.getId()), event.getEventType(), event.getPayload());
            }
        };
    }

    @Transactional
    public Delivery succeed(String eventKey, Delivery.Process work) {
        IntegrationEventEntity event = events.lockByEventKey(eventKey).orElseThrow();
        IntegrationAttemptEntity attempt = attempts.findById(work.attemptId()).orElseThrow();
        if (attempt.isOpen()) {
            Instant now = clock.instant();
            attempt.succeed(now);
            event.markProcessed(now);
        }
        return new Delivery.Acknowledge();
    }

    @Transactional
    public Delivery fail(String eventKey, Delivery.Process work, String error, String step) {
        IntegrationEventEntity event = events.lockByEventKey(eventKey).orElseThrow();
        IntegrationAttemptEntity attempt = attempts.findById(work.attemptId()).orElseThrow();
        if (!attempt.isOpen()) {
            return new Delivery.Acknowledge();
        }
        return closeFailed(event, attempt, error, step);
    }

    /**
     * Requeues events that stopped moving: the consumer died while processing, or the queue lost the
     * message. Touching the event limits this to one extra message per lease.
     */
    @Transactional
    public void recoverStalled() {
        Instant now = clock.instant();
        for (IntegrationEventEntity event : events.lockStalled(now.minus(lease()), now)) {
            if ("PROCESSING".equals(event.getStatus())) {
                attempts.findFirstByEventIdAndStatusOrderByStartedAtDesc(event.getId(), IntegrationAttemptEntity.STARTED)
                        .ifPresent(attempt -> closeFailed(event, attempt, "Processamento interrompido antes de terminar.", null));
            }
            event.touch(now);
            outbox.requeue(event);
            log.warn("Event {} stalled, requeued as {}", event.getEventKey(), event.getStatus());
        }
    }

    private Delivery closeFailed(IntegrationEventEntity event, IntegrationAttemptEntity attempt, String error, String step) {
        Instant now = clock.instant();
        attempt.fail(error, now);
        if (event.getAttemptCount() >= event.getMaxAttempts()) {
            event.markDead(error, step, now);
            log.warn("Event {} moved to dead-letter after {} attempts", event.getEventKey(), event.getAttemptCount());
            return new Delivery.DeadLetter();
        }
        int delay = BackoffPolicy.delaySeconds(
                event.getAttemptCount(),
                properties.processing().baseDelaySeconds(),
                properties.processing().maxDelaySeconds()
        );
        Instant nextAttempt = now.plusSeconds(delay);
        event.markRetry(error, step, nextAttempt, now);
        log.warn("Event {} failed attempt {}: {}", event.getEventKey(), event.getAttemptCount(), error);
        return new Delivery.Defer(nextAttempt);
    }

    private Duration lease() {
        return Duration.ofSeconds(properties.processing().leaseSeconds());
    }
}
