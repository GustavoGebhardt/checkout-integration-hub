package dev.gustavogebhardt.hub.messaging.internal;

import dev.gustavogebhardt.hub.messaging.EventQueue;
import dev.gustavogebhardt.hub.messaging.IntegrationHandler;
import dev.gustavogebhardt.hub.shared.BackoffPolicy;
import dev.gustavogebhardt.hub.shared.HubProperties;
import dev.gustavogebhardt.hub.shared.Ids;
import java.time.Clock;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import software.amazon.awssdk.services.sqs.model.Message;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Component
public class EventConsumer {

    private static final Logger log = LoggerFactory.getLogger(EventConsumer.class);

    private final SqsEventQueue queue;
    private final EventQueue eventQueue;
    private final IntegrationEventRepository events;
    private final IntegrationAttemptRepository attempts;
    private final IntegrationHandler handler;
    private final HubProperties properties;
    private final Clock clock;
    private final JsonMapper jsonMapper;
    private final TransactionTemplate transactionTemplate;

    public EventConsumer(
            SqsEventQueue queue,
            EventQueue eventQueue,
            IntegrationEventRepository events,
            IntegrationAttemptRepository attempts,
            IntegrationHandler handler,
            HubProperties properties,
            Clock clock,
            JsonMapper jsonMapper,
            TransactionTemplate transactionTemplate
    ) {
        this.queue = queue;
        this.eventQueue = eventQueue;
        this.events = events;
        this.attempts = attempts;
        this.handler = handler;
        this.properties = properties;
        this.clock = clock;
        this.jsonMapper = jsonMapper;
        this.transactionTemplate = transactionTemplate;
    }

    @Scheduled(fixedDelayString = "${hub.processing.poll-interval-ms:1000}")
    public void poll() {
        try {
            for (Message message : queue.receive()) {
                process(message);
            }
        } catch (RuntimeException ex) {
            log.warn("SQS poll failed: {}", ex.getMessage());
        }
    }

    private void process(Message message) {
        String eventKey = readEventKey(message.body());
        if (eventKey == null) {
            queue.delete(message.receiptHandle());
            return;
        }
        Boolean done = transactionTemplate.execute(status -> processInTransaction(eventKey));
        if (Boolean.TRUE.equals(done)) {
            queue.delete(message.receiptHandle());
            return;
        }
        IntegrationEventEntity event = events.findByEventKey(eventKey).orElse(null);
        if (event == null) {
            queue.delete(message.receiptHandle());
            return;
        }
        if ("DEAD".equals(event.getStatus())) {
            eventQueue.publishToDlq(message.body());
            queue.delete(message.receiptHandle());
            return;
        }
        int delay = BackoffPolicy.delaySeconds(
                event.getAttemptCount(),
                properties.processing().baseDelaySeconds(),
                properties.processing().maxDelaySeconds()
        );
        queue.changeVisibility(message.receiptHandle(), Math.max(delay, 1));
    }

    private boolean processInTransaction(String eventKey) {
        IntegrationEventEntity event = events.findByEventKey(eventKey).orElse(null);
        if (event == null) {
            return true;
        }
        if ("PROCESSED".equals(event.getStatus()) || "DEAD".equals(event.getStatus())) {
            return true;
        }
        Instant now = clock.instant();
        if (event.getNextAttemptAt() != null && event.getNextAttemptAt().isAfter(now)) {
            return false;
        }
        event.markProcessing(now);
        IntegrationAttemptEntity attempt = new IntegrationAttemptEntity(
                Ids.uuid(),
                event.getId(),
                event.getAttemptCount(),
                now
        );
        attempts.save(attempt);
        try {
            handler.handle(event.getEventType(), event.getEventKey(), event.getPayload());
            attempt.succeed(clock.instant());
            event.markProcessed(clock.instant());
            return true;
        } catch (RuntimeException ex) {
            String error = ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage();
            attempt.fail(error, clock.instant());
            if (event.getAttemptCount() >= event.getMaxAttempts()) {
                event.markDead(error, clock.instant());
                log.warn("Event {} moved to dead-letter after {} attempts", eventKey, event.getAttemptCount());
                return false;
            }
            int delay = BackoffPolicy.delaySeconds(
                    event.getAttemptCount(),
                    properties.processing().baseDelaySeconds(),
                    properties.processing().maxDelaySeconds()
            );
            event.markRetry(error, clock.instant().plusSeconds(delay), clock.instant());
            log.warn("Event {} failed attempt {}: {}", eventKey, event.getAttemptCount(), error);
            return false;
        }
    }

    private String readEventKey(String body) {
        try {
            JsonNode node = jsonMapper.readTree(body);
            JsonNode key = node.get("eventKey");
            return key == null ? null : key.asString();
        } catch (RuntimeException ex) {
            return null;
        }
    }
}
