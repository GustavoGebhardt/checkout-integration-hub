package dev.gustavogebhardt.hub.fulfillment;

import java.util.UUID;

public interface InvoiceIssuer {

    void issue(UUID orderId, String orderCode, String customerName, String customerEmail, int amountCents, String currency);
}
