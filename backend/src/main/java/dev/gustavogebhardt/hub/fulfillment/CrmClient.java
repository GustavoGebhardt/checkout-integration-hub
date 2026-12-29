package dev.gustavogebhardt.hub.fulfillment;

public interface CrmClient {

    void syncContact(String email, String name, String stage);
}
