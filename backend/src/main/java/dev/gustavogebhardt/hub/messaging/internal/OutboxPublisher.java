package dev.gustavogebhardt.hub.messaging.internal;

import dev.gustavogebhardt.hub.messaging.EventQueue;
import java.time.Clock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class OutboxPublisher {

    private static final Logger log = LoggerFactory.getLogger(OutboxPublisher.class);

    private final OutboxRepository outboxRepository;
    private final EventQueue eventQueue;
    private final Clock clock;

    public OutboxPublisher(OutboxRepository outboxRepository, EventQueue eventQueue, Clock clock) {
        this.outboxRepository = outboxRepository;
        this.eventQueue = eventQueue;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${hub.processing.poll-interval-ms:1000}")
    @Transactional
    public void publishPending() {
        for (OutboxMessage message : outboxRepository.lockPending()) {
            try {
                String body = "{\"eventKey\":\"" + message.getEventKey() + "\"}";
                eventQueue.publish(body);
                message.markPublished(clock.instant());
            } catch (RuntimeException ex) {
                message.markAttempt();
                log.warn("Outbox publish failed for {}: {}", message.getEventKey(), ex.getMessage());
            }
        }
    }
}
