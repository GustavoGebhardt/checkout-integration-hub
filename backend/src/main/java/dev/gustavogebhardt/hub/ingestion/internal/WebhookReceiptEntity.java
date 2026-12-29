package dev.gustavogebhardt.hub.ingestion.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "webhook_receipts")
public class WebhookReceiptEntity {

    @Id
    private UUID id;
    private String provider;
    @Column(name = "event_id")
    private String eventId;
    @Column(name = "event_type")
    private String eventType;
    @Column(columnDefinition = "TEXT")
    private String payload;
    private String status;
    @Column(name = "error_message")
    private String errorMessage;
    @Column(name = "received_at")
    private Instant receivedAt;
    @Column(name = "processed_at")
    private Instant processedAt;

    protected WebhookReceiptEntity() {
    }

    public WebhookReceiptEntity(UUID id, String provider, String eventId, String eventType, String payload, Instant receivedAt) {
        this.id = id;
        this.provider = provider;
        this.eventId = eventId;
        this.eventType = eventType;
        this.payload = payload;
        this.status = "RECEIVED";
        this.receivedAt = receivedAt;
    }

    public void markProcessed(Instant at) {
        this.status = "PROCESSED";
        this.processedAt = at;
    }

    public void markDuplicate() {
        this.status = "DUPLICATE";
    }

    public String getStatus() {
        return status;
    }
}
