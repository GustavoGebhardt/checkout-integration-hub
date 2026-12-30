package dev.gustavogebhardt.hub.fulfillment;

public interface CrmClient {

    /** Must be safe to repeat for the same event key. */
    void syncContact(String eventKey, String email, String name, String stage);
}
