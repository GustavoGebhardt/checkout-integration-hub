package dev.gustavogebhardt.hub.messaging;

public interface Outbox {

    void enqueue(String eventKey, String eventType, String payloadJson, String correlationId);
}
