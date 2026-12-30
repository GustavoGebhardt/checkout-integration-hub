package dev.gustavogebhardt.hub.messaging.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "integration_attempts")
public class IntegrationAttemptEntity {

    static final String STARTED = "STARTED";

    @Id
    private UUID id;

    @Column(name = "event_id", nullable = false)
    private UUID eventId;

    @Column(name = "attempt_number", nullable = false)
    private int attemptNumber;

    @Column(nullable = false)
    private String status;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(name = "finished_at")
    private Instant finishedAt;

    protected IntegrationAttemptEntity() {
    }

    public IntegrationAttemptEntity(UUID id, UUID eventId, int attemptNumber, Instant startedAt) {
        this.id = id;
        this.eventId = eventId;
        this.attemptNumber = attemptNumber;
        this.status = STARTED;
        this.startedAt = startedAt;
    }

    public void succeed(Instant finishedAt) {
        this.status = "SUCCEEDED";
        this.finishedAt = finishedAt;
    }

    public void fail(String error, Instant finishedAt) {
        this.status = "FAILED";
        this.errorMessage = error;
        this.finishedAt = finishedAt;
    }

    public boolean isOpen() {
        return STARTED.equals(status);
    }

    public UUID getId() {
        return id;
    }

    public UUID getEventId() {
        return eventId;
    }

    public int getAttemptNumber() {
        return attemptNumber;
    }

    public String getStatus() {
        return status;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public Instant getFinishedAt() {
        return finishedAt;
    }
}
