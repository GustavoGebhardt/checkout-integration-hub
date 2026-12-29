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

    List<DayBucket> series();

    record DayBucket(String day, long processed, long retrying, long dead, long queued, long total) {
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
