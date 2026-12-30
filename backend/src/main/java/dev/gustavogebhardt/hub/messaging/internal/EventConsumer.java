package dev.gustavogebhardt.hub.messaging.internal;

import dev.gustavogebhardt.hub.messaging.IntegrationHandler;
import dev.gustavogebhardt.hub.messaging.StepFailedException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.services.sqs.model.Message;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

@Component
public class EventConsumer {

    private static final Logger log = LoggerFactory.getLogger(EventConsumer.class);

    private final SqsEventQueue queue;
    private final EventLifecycle lifecycle;
    private final IntegrationHandler handler;
    private final Clock clock;
    private final JsonMapper jsonMapper;

    public EventConsumer(
            SqsEventQueue queue,
            EventLifecycle lifecycle,
            IntegrationHandler handler,
            Clock clock,
            JsonMapper jsonMapper
    ) {
        this.queue = queue;
        this.lifecycle = lifecycle;
        this.handler = handler;
        this.clock = clock;
        this.jsonMapper = jsonMapper;
    }

    @Scheduled(fixedDelayString = "${hub.processing.poll-interval-ms:1000}")
    public void poll() {
        try {
            queue.receive().forEach(this::consume);
        } catch (RuntimeException ex) {
            log.warn("SQS poll failed: {}", ex.getMessage());
        }
    }

    /** A message that fails here is not deleted, so the queue delivers it again. */
    private void consume(Message message) {
        try {
            process(message);
        } catch (RuntimeException ex) {
            log.warn("Message {} will be redelivered: {}", message.messageId(), ex.getMessage());
        }
    }

    private void process(Message message) {
        String eventKey = readEventKey(message.body());
        if (eventKey == null) {
            log.warn("Discarding message {} without an event key", message.messageId());
            queue.delete(message.receiptHandle());
            return;
        }
        Delivery delivery = lifecycle.claim(eventKey);
        if (delivery instanceof Delivery.Process work) {
            delivery = handle(eventKey, work);
        }
        switch (delivery) {
            case Delivery.Defer defer -> queue.changeVisibility(message.receiptHandle(), secondsUntil(defer.until()));
            case Delivery.DeadLetter _ -> {
                queue.publishToDlq(eventKey);
                queue.delete(message.receiptHandle());
            }
            case Delivery.Acknowledge _ -> queue.delete(message.receiptHandle());
            case Delivery.Process _ -> throw new IllegalStateException("Attempt was not settled for " + eventKey);
        }
    }

    private Delivery handle(String eventKey, Delivery.Process work) {
        try {
            handler.handle(work.eventType(), eventKey, work.payload(), work.attempt());
        } catch (RuntimeException ex) {
            String error = ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage();
            return lifecycle.fail(eventKey, work, error, ex instanceof StepFailedException failed ? failed.step() : null);
        }
        return lifecycle.succeed(eventKey, work);
    }

    private int secondsUntil(Instant instant) {
        long millis = Duration.between(clock.instant(), instant).toMillis();
        return (int) Math.max(1, Math.ceilDiv(millis, 1000L));
    }

    private String readEventKey(String body) {
        try {
            return jsonMapper.readTree(body).path("eventKey").asString(null);
        } catch (JacksonException ex) {
            return null;
        }
    }
}
