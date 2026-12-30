package dev.gustavogebhardt.hub.commerce.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "orders")
public class OrderEntity {

    @Id
    private UUID id;
    @Column(name = "public_code")
    private String publicCode;
    @Column(name = "offer_id")
    private UUID offerId;
    @Column(name = "customer_name")
    private String customerName;
    @Column(name = "customer_email")
    private String customerEmail;
    @Column(name = "customer_document")
    private String customerDocument;
    @Column(name = "amount_cents")
    private int amountCents;
    private String currency;
    private String status;
    @Column(name = "payment_method")
    private String paymentMethod;
    @Column(name = "demo_scenario")
    private String demoScenario;
    @Column(name = "created_at")
    private Instant createdAt;
    @Column(name = "paid_at")
    private Instant paidAt;

    protected OrderEntity() {
    }

    public OrderEntity(
            UUID id,
            String publicCode,
            UUID offerId,
            String customerName,
            String customerEmail,
            String customerDocument,
            int amountCents,
            String currency,
            String paymentMethod,
            String demoScenario,
            Instant createdAt
    ) {
        this.id = id;
        this.publicCode = publicCode;
        this.offerId = offerId;
        this.customerName = customerName;
        this.customerEmail = customerEmail;
        this.customerDocument = customerDocument;
        this.amountCents = amountCents;
        this.currency = currency;
        this.status = "PENDING";
        this.paymentMethod = paymentMethod;
        this.demoScenario = demoScenario;
        this.createdAt = createdAt;
    }

    public void markPaid(Instant paidAt) {
        this.status = "PAID";
        this.paidAt = paidAt;
    }

    public void markFailed() {
        this.status = "FAILED";
    }

    public boolean isPaid() {
        return "PAID".equals(status);
    }

    public UUID getId() {
        return id;
    }

    public String getPublicCode() {
        return publicCode;
    }

    public String getCustomerName() {
        return customerName;
    }

    public String getCustomerEmail() {
        return customerEmail;
    }

    public int getAmountCents() {
        return amountCents;
    }

    public String getCurrency() {
        return currency;
    }

    public String getStatus() {
        return status;
    }

    public String getPaymentMethod() {
        return paymentMethod;
    }

    public String getDemoScenario() {
        return demoScenario;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getPaidAt() {
        return paidAt;
    }
}
