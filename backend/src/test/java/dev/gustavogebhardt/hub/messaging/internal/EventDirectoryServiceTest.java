package dev.gustavogebhardt.hub.messaging.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.gustavogebhardt.hub.messaging.EventDirectory;
import dev.gustavogebhardt.hub.shared.ApiException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class EventDirectoryServiceTest {

    // 23:30 on 28 Dec in São Paulo, already 29 Dec in UTC.
    private static final Instant NOW = Instant.parse("2026-12-29T02:30:00Z");

    private final IntegrationEventRepository events = mock(IntegrationEventRepository.class);
    private final IntegrationAttemptRepository attempts = mock(IntegrationAttemptRepository.class);
    private final OutboxService outbox = mock(OutboxService.class);
    private final EventDirectoryService service = new EventDirectoryService(
            events, attempts, outbox, Clock.fixed(NOW, ZoneOffset.UTC), JsonMapper.builder().build());

    @Test
    void manualRetryPublishesThroughTheOutbox() {
        IntegrationEventEntity event = event("{}");
        event.markDead("CRM fora do ar", "CRM", NOW);
        when(events.lockById(event.getId())).thenReturn(Optional.of(event));

        EventDirectory.EventSummary summary = service.retry(event.getId());

        assertThat(summary.status()).isEqualTo("QUEUED");
        assertThat(summary.attemptCount()).isZero();
        verify(outbox).requeue(event);
    }

    @Test
    void manualRetryIsRefusedWhileTheEventIsBeingProcessed() {
        IntegrationEventEntity event = event("{}");
        event.markProcessing(NOW);
        when(events.lockById(event.getId())).thenReturn(Optional.of(event));

        assertThatThrownBy(() -> service.retry(event.getId())).isInstanceOf(ApiException.class);
        verifyNoInteractions(outbox);
    }

    @Test
    void referenceKeepsQuotesInsideACustomerName() {
        IntegrationEventEntity event = event("{\"name\":\"Ana \\\"Nina\\\" Alves\"}");
        when(events.findById(event.getId())).thenReturn(Optional.of(event));

        assertThat(service.detail(event.getId()).event().reference()).isEqualTo("Ana \"Nina\" Alves");
    }

    @Test
    void timelineReadsOldestFirstAndKeepsOldStoppedEvents() {
        Instant from = NOW.minusSeconds(3600);
        IntegrationEventEntity older = event("{\"name\":\"Lia\"}");
        IntegrationEventEntity newer = event("{\"name\":\"Caio\",\"publicCode\":\"C1\",\"method\":\"PIX\",\"amountCents\":49700}");
        IntegrationEventEntity stopped = event("{}");
        stopped.markDead("CRM fora do ar", "CRM", NOW);
        when(events.findByCreatedAtGreaterThanEqualOrderByCreatedAtDesc(eq(from), any())).thenReturn(List.of(newer, older));
        when(events.findByStatusOrderByCreatedAtDesc(eq("DEAD"), any())).thenReturn(List.of(stopped));

        EventDirectory.Timeline timeline = service.timeline(from);

        assertThat(timeline.events()).extracting(EventDirectory.Trace::name).containsExactly("Lia", "Caio");
        assertThat(timeline.events().getLast().amountCents()).isEqualTo(49700);
        assertThat(timeline.stopped()).extracting(EventDirectory.Trace::failedStep).containsExactly("CRM");
    }

    private static IntegrationEventEntity event(String payload) {
        return new IntegrationEventEntity(UUID.randomUUID(), "lead.captured:1", "lead.captured", payload, null, 5, NOW);
    }
}
