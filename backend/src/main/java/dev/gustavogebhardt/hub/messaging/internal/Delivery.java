package dev.gustavogebhardt.hub.messaging.internal;

import java.time.Instant;
import java.util.UUID;

/** What the consumer has to do next with a queue message. */
sealed interface Delivery {

    /** This consumer owns the attempt and must run the handler. */
    record Process(UUID attemptId, int attempt, String eventType, String payload) implements Delivery {
    }

    /** Not due yet, or owned by another consumer: hide the message until then. */
    record Defer(Instant until) implements Delivery {
    }

    /** Nothing left to do: delete the message. */
    record Acknowledge() implements Delivery {
    }

    /** Attempts exhausted: move the message to the dead-letter queue. */
    record DeadLetter() implements Delivery {
    }
}
