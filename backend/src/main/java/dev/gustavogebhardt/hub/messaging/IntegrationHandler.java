package dev.gustavogebhardt.hub.messaging;

public interface IntegrationHandler {

    void handle(String eventType, String eventKey, String payloadJson);
}
