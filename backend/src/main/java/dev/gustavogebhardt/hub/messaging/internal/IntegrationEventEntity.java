package dev.gustavogebhardt.hub.messaging.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "integration_events")
public class IntegrationEventEntity {

    @Id
    private UUID id;

    @Column(name = "event_key", nullable = false, unique = true)
    private String eventKey;

    @Column(name = "event_type", nullable = false)
    private String eventType;

    @Column(nullable = false)
    private String status;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String payload;

    @Column(name = "correlation_id")
    private String correlationId;

    @Column(name = "attempt_count", nullable = false)
    private int attemptCount;

    @Column(name = "max_attempts", nullable = false)
    private int maxAttempts;

    @Column(name = "next_attempt_at")
    private Instant nextAttemptAt;

    @Column(name = "last_error", columnDefinition = "TEXT")
    private String lastError;

    @Column(name = "failed_step")
    private String failedStep;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    protected IntegrationEventEntity() {
    }

    public IntegrationEventEntity(
            UUID id,
            String eventKey,
            String eventType,
            String payload,
            String correlationId,
            int maxAttempts,
            Instant now
    ) {
        this.id = id;
        this.eventKey = eventKey;
        this.eventType = eventType;
        this.status = "QUEUED";
        this.payload = payload;
        this.correlationId = correlationId;
        this.attemptCount = 0;
        this.maxAttempts = maxAttempts;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public UUID getId() {
        return id;
    }

    public String getEventKey() {
        return eventKey;
    }

    public String getEventType() {
        return eventType;
    }

    public String getStatus() {
        return status;
    }

    public String getPayload() {
        return payload;
    }

    public String getCorrelationId() {
        return correlationId;
    }

    public int getAttemptCount() {
        return attemptCount;
    }

    public int getMaxAttempts() {
        return maxAttempts;
    }

    public Instant getNextAttemptAt() {
        return nextAttemptAt;
    }

    public String getLastError() {
        return lastError;
    }

    public String getFailedStep() {
        return failedStep;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public void markProcessing(Instant now) {
        this.status = "PROCESSING";
        this.attemptCount = this.attemptCount + 1;
        this.updatedAt = now;
    }

    public void markProcessed(Instant now) {
        this.status = "PROCESSED";
        this.lastError = null;
        this.failedStep = null;
        this.nextAttemptAt = null;
        this.updatedAt = now;
        this.completedAt = now;
    }

    public void markRetry(String error, String step, Instant nextAttempt, Instant now) {
        this.status = "RETRYING";
        this.lastError = error;
        this.failedStep = step;
        this.nextAttemptAt = nextAttempt;
        this.updatedAt = now;
    }

    public void markDead(String error, String step, Instant now) {
        this.status = "DEAD";
        this.lastError = error;
        this.failedStep = step;
        this.nextAttemptAt = null;
        this.updatedAt = now;
        this.completedAt = now;
    }

    public void markQueuedForRetry(Instant now) {
        this.status = "QUEUED";
        this.attemptCount = 0;
        this.nextAttemptAt = now;
        this.completedAt = null;
        this.updatedAt = now;
    }

    public void touch(Instant now) {
        this.updatedAt = now;
    }
}
