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

    public String getStatus() {
        return status;
    }
}
