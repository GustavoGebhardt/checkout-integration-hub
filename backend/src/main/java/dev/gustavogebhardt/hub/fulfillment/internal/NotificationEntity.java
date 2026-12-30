package dev.gustavogebhardt.hub.fulfillment.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "notifications")
public class NotificationEntity {

    static final String EMAIL = "email";

    @Id
    private UUID id;
    @Column(name = "event_key")
    private String eventKey;
    private String channel;
    private String recipient;
    private String subject;
    @Column(columnDefinition = "TEXT")
    private String body;
    private String status;
    @Column(name = "created_at")
    private Instant createdAt;

    protected NotificationEntity() {
    }

    public NotificationEntity(UUID id, String eventKey, String recipient, String subject, String body, Instant createdAt) {
        this.id = id;
        this.eventKey = eventKey;
        this.channel = EMAIL;
        this.recipient = recipient;
        this.subject = subject;
        this.body = body;
        this.status = "SENT";
        this.createdAt = createdAt;
    }
}
