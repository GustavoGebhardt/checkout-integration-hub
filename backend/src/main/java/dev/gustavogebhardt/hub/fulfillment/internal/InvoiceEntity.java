package dev.gustavogebhardt.hub.fulfillment.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "invoices")
public class InvoiceEntity {

    @Id
    private UUID id;
    @Column(name = "order_id")
    private UUID orderId;
    private String number;
    @Column(name = "amount_cents")
    private int amountCents;
    private String currency;
    @Column(columnDefinition = "TEXT")
    private String body;
    @Column(name = "issued_at")
    private Instant issuedAt;

    protected InvoiceEntity() {
    }

    public InvoiceEntity(UUID id, UUID orderId, String number, int amountCents, String currency, String body, Instant issuedAt) {
        this.id = id;
        this.orderId = orderId;
        this.number = number;
        this.amountCents = amountCents;
        this.currency = currency;
        this.body = body;
        this.issuedAt = issuedAt;
    }
}
