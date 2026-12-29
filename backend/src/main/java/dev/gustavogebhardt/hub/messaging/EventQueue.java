package dev.gustavogebhardt.hub.messaging;

public interface EventQueue {

    void publish(String body);

    void publishToDlq(String body);
}
