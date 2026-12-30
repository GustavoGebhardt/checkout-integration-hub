package dev.gustavogebhardt.hub.messaging;

public interface IntegrationHandler {

    /**
     * Runs outside any database transaction and may be called again for the same event,
     * so every side effect has to be safe to repeat or be skipped when already done.
     *
     * @param attempt how many times this event has been tried, this one and those before a replay included
     */
    void handle(String eventType, String eventKey, String payloadJson, int attempt);
}
