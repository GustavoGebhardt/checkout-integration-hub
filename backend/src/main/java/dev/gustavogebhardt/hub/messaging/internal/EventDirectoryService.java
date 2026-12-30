package dev.gustavogebhardt.hub.messaging.internal;

import dev.gustavogebhardt.hub.messaging.EventDirectory;
import dev.gustavogebhardt.hub.shared.ApiException;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Service
public class EventDirectoryService implements EventDirectory {

    private static final int TIMELINE_LIMIT = 3000;
    private static final int STOPPED_LIMIT = 100;

    private final IntegrationEventRepository events;
    private final IntegrationAttemptRepository attempts;
    private final OutboxService outbox;
    private final Clock clock;
    private final JsonMapper jsonMapper;

    public EventDirectoryService(
            IntegrationEventRepository events,
            IntegrationAttemptRepository attempts,
            OutboxService outbox,
            Clock clock,
            JsonMapper jsonMapper
    ) {
        this.events = events;
        this.attempts = attempts;
        this.outbox = outbox;
        this.clock = clock;
        this.jsonMapper = jsonMapper;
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
        var attemptViews = attempts.findByEventIdOrderByStartedAtAsc(id).stream()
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

    /** Goes through the outbox, so the message is only published after this change is committed. */
    @Override
    @Transactional
    public EventSummary retry(UUID id) {
        IntegrationEventEntity event = events.lockById(id)
                .orElseThrow(() -> ApiException.notFound("Evento não encontrado."));
        if (!"DEAD".equals(event.getStatus()) && !"RETRYING".equals(event.getStatus())) {
            throw ApiException.conflict("NOT_RETRYABLE", "Só é possível reenviar eventos com falha ou falha definitiva.");
        }
        event.markQueuedForRetry(clock.instant());
        outbox.requeue(event);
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

    @Override
    @Transactional(readOnly = true)
    public Timeline timeline(Instant from) {
        List<Trace> recent = events.findByCreatedAtGreaterThanEqualOrderByCreatedAtDesc(from, Limit.of(TIMELINE_LIMIT)).stream()
                .map(this::toTrace)
                .toList()
                .reversed();
        List<Trace> stopped = events.findByStatusOrderByCreatedAtDesc("DEAD", Limit.of(STOPPED_LIMIT)).stream()
                .map(this::toTrace)
                .toList();
        return new Timeline(from, clock.instant(), recent, stopped);
    }

    private Trace toTrace(IntegrationEventEntity event) {
        JsonNode payload = readPayload(event.getPayload());
        return new Trace(
                event.getId(),
                event.getEventType(),
                event.getStatus(),
                payload.path("name").asString(null),
                payload.path("publicCode").asString(null),
                payload.path("method").asString(null),
                payload.path("amountCents").isNumber() ? payload.path("amountCents").asInt() : null,
                event.getFailedStep(),
                event.getAttemptCount(),
                event.getCreatedAt(),
                event.getCompletedAt()
        );
    }

    private EventSummary toSummary(IntegrationEventEntity event) {
        return new EventSummary(
                event.getId(),
                event.getEventKey(),
                event.getEventType(),
                event.getStatus(),
                event.getCorrelationId(),
                referenceOf(event),
                event.getAttemptCount(),
                event.getMaxAttempts(),
                event.getLastError(),
                event.getFailedStep(),
                event.getCreatedAt(),
                event.getUpdatedAt()
        );
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }

    private String referenceOf(IntegrationEventEntity event) {
        JsonNode payload = readPayload(event.getPayload());
        String publicCode = payload.path("publicCode").asString(null);
        if (publicCode != null) {
            return publicCode;
        }
        String name = payload.path("name").asString(null);
        if (name != null) {
            return name;
        }
        String correlation = event.getCorrelationId();
        if (correlation != null && correlation.matches("[0-9a-fA-F-]{36}")) {
            return "Lead";
        }
        return correlation;
    }

    private JsonNode readPayload(String payload) {
        try {
            return jsonMapper.readTree(payload);
        } catch (JacksonException ex) {
            return jsonMapper.createObjectNode();
        }
    }
}
