package dev.gustavogebhardt.hub.fulfillment;

public interface EmailClient {

    void send(String recipient, String subject, String body);
}
