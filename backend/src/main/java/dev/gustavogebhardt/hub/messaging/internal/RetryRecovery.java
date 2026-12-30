package dev.gustavogebhardt.hub.messaging.internal;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class RetryRecovery {

    private final EventLifecycle lifecycle;

    public RetryRecovery(EventLifecycle lifecycle) {
        this.lifecycle = lifecycle;
    }

    @Scheduled(fixedDelay = 5000)
    public void requeueStalled() {
        lifecycle.recoverStalled();
    }
}
