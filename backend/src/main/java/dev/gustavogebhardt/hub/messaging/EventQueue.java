package dev.gustavogebhardt.hub.messaging;

public interface EventQueue {

    void publish(String eventKey);

    void publishToDlq(String eventKey);
}
