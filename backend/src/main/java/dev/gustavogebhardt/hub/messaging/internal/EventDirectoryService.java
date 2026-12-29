package dev.gustavogebhardt.hub.messaging.internal;

import dev.gustavogebhardt.hub.messaging.EventDirectory;
import dev.gustavogebhardt.hub.messaging.EventQueue;
import dev.gustavogebhardt.hub.shared.ApiException;
import java.time.Clock;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EventDirectoryService implements EventDirectory {

    private final IntegrationEventRepository events;
    private final IntegrationAttemptRepository attempts;
    private final EventQueue eventQueue;
    private final Clock clock;

    public EventDirectoryService(
            IntegrationEventRepository events,
            IntegrationAttemptRepository attempts,
            EventQueue eventQueue,
            Clock clock
    ) {
        this.events = events;
        this.attempts = attempts;
        this.eventQueue = eventQueue;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<EventSummary> search(String status, String type, Pageable pageable) {
        return events.search(blankToNull(status), blankToNull(type), pageable).map(this::toSummary);
    }

    @Override
    @Transactional(readOnly = true)
    public EventDetail detail(UUID id) {
        IntegrationEventEntity event = events.findById(id)
                .orElseThrow(() -> ApiException.notFound("Evento não encontrado."));
        var attemptViews = attempts.findByEventIdOrderByAttemptNumberAsc(id).stream()
                .map(attempt -> new AttemptView(
                        attempt.getAttemptNumber(),
                        attempt.getStatus(),
                        attempt.getErrorMessage(),
                        attempt.getStartedAt(),
                        attempt.getFinishedAt()
                ))
                .toList();
        return new EventDetail(toSummary(event), event.getPayload(), event.getNextAttemptAt(), event.getCompletedAt(), attemptViews);
    }

    @Override
    @Transactional
    public EventSummary retry(UUID id) {
        IntegrationEventEntity event = events.findById(id)
                .orElseThrow(() -> ApiException.notFound("Evento não encontrado."));
        if (!"DEAD".equals(event.getStatus()) && !"RETRYING".equals(event.getStatus())) {
            throw ApiException.conflict("NOT_RETRYABLE", "Só é possível reenviar eventos com falha ou na fila de mortos.");
        }
        event.markQueuedForRetry(clock.instant());
        eventQueue.publish("{\"eventKey\":\"" + event.getEventKey() + "\"}");
        return toSummary(event);
    }

    @Override
    @Transactional(readOnly = true)
    public Kpis kpis() {
        long processed = events.countByStatus("PROCESSED");
        long retrying = events.countByStatus("RETRYING");
        long dead = events.countByStatus("DEAD");
        long queued = events.countByStatus("QUEUED");
        long processing = events.countByStatus("PROCESSING");
        return new Kpis(events.count(), processed, retrying, dead, queued, processing);
    }

    private EventSummary toSummary(IntegrationEventEntity event) {
        return new EventSummary(
                event.getId(),
                event.getEventKey(),
                event.getEventType(),
                event.getStatus(),
                event.getCorrelationId(),
                event.getAttemptCount(),
                event.getMaxAttempts(),
                event.getLastError(),
                event.getCreatedAt(),
                event.getUpdatedAt()
        );
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }
}
