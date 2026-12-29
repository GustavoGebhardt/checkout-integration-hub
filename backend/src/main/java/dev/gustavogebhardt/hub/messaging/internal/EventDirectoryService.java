package dev.gustavogebhardt.hub.messaging.internal;

import dev.gustavogebhardt.hub.messaging.EventDirectory;
import dev.gustavogebhardt.hub.messaging.EventQueue;
import dev.gustavogebhardt.hub.shared.ApiException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
            throw ApiException.conflict("NOT_RETRYABLE", "Só é possível reenviar eventos com falha ou falha definitiva.");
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

    @Override
    @Transactional(readOnly = true)
    public List<DayBucket> series() {
        ZoneId zone = ZoneId.of("America/Sao_Paulo");
        LocalDate today = LocalDate.now(clock.withZone(zone));
        Map<LocalDate, long[]> buckets = new LinkedHashMap<>();
        for (int offset = 13; offset >= 0; offset--) {
            buckets.put(today.minusDays(offset), new long[5]);
        }
        for (IntegrationEventEntity event : events.findAll()) {
            LocalDate day = event.getCreatedAt().atZone(zone).toLocalDate();
            long[] counts = buckets.get(day);
            if (counts == null) {
                continue;
            }
            counts[4]++;
            switch (event.getStatus()) {
                case "PROCESSED" -> counts[0]++;
                case "RETRYING" -> counts[1]++;
                case "DEAD" -> counts[2]++;
                case "QUEUED", "PROCESSING" -> counts[3]++;
                default -> {
                }
            }
        }
        List<DayBucket> series = new ArrayList<>();
        buckets.forEach((day, counts) -> series.add(new DayBucket(day.toString(), counts[0], counts[1], counts[2], counts[3], counts[4])));
        return series;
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
                event.getCreatedAt(),
                event.getUpdatedAt()
        );
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }

    private static String referenceOf(IntegrationEventEntity event) {
        String payload = event.getPayload() == null ? "" : event.getPayload();
        String publicCode = jsonField(payload, "publicCode");
        if (publicCode != null) {
            return publicCode;
        }
        String name = jsonField(payload, "name");
        if (name != null) {
            return name;
        }
        String correlation = event.getCorrelationId();
        if (correlation != null && correlation.matches("[0-9a-fA-F-]{36}")) {
            return "Lead";
        }
        return correlation;
    }

    private static String jsonField(String payload, String field) {
        String marker = "\"" + field + "\":\"";
        int start = payload.indexOf(marker);
        if (start < 0) {
            return null;
        }
        int from = start + marker.length();
        int end = payload.indexOf('"', from);
        return end > from ? payload.substring(from, end) : null;
    }
}
