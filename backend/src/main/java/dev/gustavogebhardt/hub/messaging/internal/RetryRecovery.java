package dev.gustavogebhardt.hub.messaging.internal;

import dev.gustavogebhardt.hub.messaging.EventQueue;
import java.time.Clock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class RetryRecovery {

    private final IntegrationEventRepository events;
    private final EventQueue eventQueue;
    private final Clock clock;

    public RetryRecovery(IntegrationEventRepository events, EventQueue eventQueue, Clock clock) {
        this.events = events;
        this.eventQueue = eventQueue;
        this.clock = clock;
    }

    @Scheduled(fixedDelay = 5000)
    @Transactional(readOnly = true)
    public void republishDueRetries() {
        events.findAll().stream()
                .filter(event -> "RETRYING".equals(event.getStatus()))
                .filter(event -> event.getNextAttemptAt() == null || !event.getNextAttemptAt().isAfter(clock.instant()))
                .forEach(event -> eventQueue.publish("{\"eventKey\":\"" + event.getEventKey() + "\"}"));
    }
}
