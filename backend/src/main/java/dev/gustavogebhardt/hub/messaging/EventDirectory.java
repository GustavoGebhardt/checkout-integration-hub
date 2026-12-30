package dev.gustavogebhardt.hub.messaging;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface EventDirectory {

    Page<EventSummary> search(String status, String type, Pageable pageable);

    EventDetail detail(UUID id);

    EventSummary retry(UUID id);

    Kpis kpis();

    /** Every event since the given moment, oldest first, plus the ones that are stopped no matter how old they are. */
    Timeline timeline(Instant from);

    record Timeline(Instant from, Instant to, List<Trace> events, List<Trace> stopped) {
    }

    /** One event as the operator recognizes it: who it is about, how long it took and where it stopped. */
    record Trace(
            UUID id,
            String eventType,
            String status,
            String name,
            String reference,
            String method,
            Integer amountCents,
            String failedStep,
            int attemptCount,
            Instant createdAt,
            Instant completedAt
    ) {
    }

    record EventSummary(
            UUID id,
            String eventKey,
            String eventType,
            String status,
            String correlationId,
            String reference,
            int attemptCount,
            int maxAttempts,
            String lastError,
            String failedStep,
            Instant createdAt,
            Instant updatedAt
    ) {
    }

    record AttemptView(
            int attemptNumber,
            String status,
            String errorMessage,
            Instant startedAt,
            Instant finishedAt
    ) {
    }

    record EventDetail(EventSummary event, String payload, Instant nextAttemptAt, Instant completedAt, List<AttemptView> attempts) {
    }

    record Kpis(
            long total,
            long processed,
            long retrying,
            long dead,
            long queued,
            long processing
    ) {
    }
}
