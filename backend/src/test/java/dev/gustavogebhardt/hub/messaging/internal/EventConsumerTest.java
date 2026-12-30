package dev.gustavogebhardt.hub.messaging.internal;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.gustavogebhardt.hub.messaging.IntegrationHandler;
import dev.gustavogebhardt.hub.messaging.StepFailedException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.services.sqs.model.Message;
import tools.jackson.databind.json.JsonMapper;

class EventConsumerTest {

    private static final Instant NOW = Instant.parse("2026-12-29T12:00:00Z");

    private final SqsEventQueue queue = mock(SqsEventQueue.class);
    private final EventLifecycle lifecycle = mock(EventLifecycle.class);
    private final IntegrationHandler handler = mock(IntegrationHandler.class);
    private final EventConsumer consumer = new EventConsumer(
            queue, lifecycle, handler, Clock.fixed(NOW, ZoneOffset.UTC), JsonMapper.builder().build());

    @Test
    void settlesTheAttemptBeforeDeletingTheMessage() {
        Delivery.Process work = work();
        receive("a");
        when(lifecycle.claim("a")).thenReturn(work);
        when(lifecycle.succeed("a", work)).thenReturn(new Delivery.Acknowledge());

        consumer.poll();

        var order = inOrder(lifecycle, handler, queue);
        order.verify(lifecycle).claim("a");
        order.verify(handler).handle("payment.paid", "a", "{}", 1);
        order.verify(lifecycle).succeed("a", work);
        order.verify(queue).delete("receipt-a");
    }

    @Test
    void doesNotRunTheHandlerWhenAnotherConsumerOwnsTheEvent() {
        receive("a");
        when(lifecycle.claim("a")).thenReturn(new Delivery.Defer(NOW.plusMillis(4200)));

        consumer.poll();

        verify(handler, never()).handle(anyString(), anyString(), anyString(), anyInt());
        verify(queue).changeVisibility("receipt-a", 5);
        verify(queue, never()).delete(anyString());
    }

    @Test
    void keepsTheMessageWhenTheDeadLetterQueueIsUnavailable() {
        receive("a");
        when(lifecycle.claim("a")).thenReturn(new Delivery.DeadLetter());
        doThrow(new IllegalStateException("queue down")).when(queue).publishToDlq("a");

        consumer.poll();

        verify(queue, never()).delete(anyString());
    }

    @Test
    void oneBrokenMessageDoesNotStopTheRestOfTheBatch() {
        receive("a", "b");
        when(lifecycle.claim("a")).thenThrow(new IllegalStateException("database blip"));
        when(lifecycle.claim("b")).thenReturn(new Delivery.Acknowledge());

        consumer.poll();

        verify(queue, never()).delete("receipt-a");
        verify(queue).delete("receipt-b");
    }

    @Test
    void recordsTheFailureOfTheHandler() {
        Delivery.Process work = work();
        receive("a");
        when(lifecycle.claim("a")).thenReturn(work);
        doThrow(new StepFailedException("CRM", new IllegalStateException("CRM respondeu 503"))).when(handler).handle(any(), any(), any(), anyInt());
        when(lifecycle.fail("a", work, "CRM respondeu 503", "CRM")).thenReturn(new Delivery.Defer(NOW.plusSeconds(2)));

        consumer.poll();

        verify(queue).changeVisibility("receipt-a", 2);
        verify(lifecycle, never()).succeed(any(), any());
    }

    private void receive(String... keys) {
        when(queue.receive()).thenReturn(List.of(keys).stream()
                .map(key -> Message.builder()
                        .messageId(key)
                        .receiptHandle("receipt-" + key)
                        .body("{\"eventKey\":\"" + key + "\"}")
                        .build())
                .toList());
    }

    private static Delivery.Process work() {
        return new Delivery.Process(UUID.randomUUID(), 1, "payment.paid", "{}");
    }
}
