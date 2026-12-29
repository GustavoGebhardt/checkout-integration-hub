package dev.gustavogebhardt.hub.commerce.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "payments")
public class PaymentEntity {

    @Id
    private UUID id;
    @Column(name = "order_id")
    private UUID orderId;
    private String provider;
    @Column(name = "provider_ref")
    private String providerRef;
    private String method;
    private String status;
    @Column(name = "amount_cents")
    private int amountCents;
    @Column(name = "pix_copy_paste")
    private String pixCopyPaste;
    @Column(name = "pix_expires_at")
    private Instant pixExpiresAt;
    @Column(name = "card_brand")
    private String cardBrand;
    @Column(name = "card_last4")
    private String cardLast4;
    @Column(name = "created_at")
    private Instant createdAt;
    @Column(name = "updated_at")
    private Instant updatedAt;

    protected PaymentEntity() {
    }

    public PaymentEntity(
            UUID id,
            UUID orderId,
            String provider,
            String providerRef,
            String method,
            String status,
            int amountCents,
            String pixCopyPaste,
            Instant pixExpiresAt,
            String cardBrand,
            String cardLast4,
            Instant now
    ) {
        this.id = id;
        this.orderId = orderId;
        this.provider = provider;
        this.providerRef = providerRef;
        this.method = method;
        this.status = status;
        this.amountCents = amountCents;
        this.pixCopyPaste = pixCopyPaste;
        this.pixExpiresAt = pixExpiresAt;
        this.cardBrand = cardBrand;
        this.cardLast4 = cardLast4;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void mark(String status, Instant now) {
        this.status = status;
        this.updatedAt = now;
    }

    public UUID getId() {
        return id;
    }

    public UUID getOrderId() {
        return orderId;
    }

    public String getProvider() {
        return provider;
    }

    public String getProviderRef() {
        return providerRef;
    }

    public String getMethod() {
        return method;
    }

    public String getStatus() {
        return status;
    }

    public String getPixCopyPaste() {
        return pixCopyPaste;
    }

    public Instant getPixExpiresAt() {
        return pixExpiresAt;
    }

    public String getCardBrand() {
        return cardBrand;
    }

    public String getCardLast4() {
        return cardLast4;
    }
}
