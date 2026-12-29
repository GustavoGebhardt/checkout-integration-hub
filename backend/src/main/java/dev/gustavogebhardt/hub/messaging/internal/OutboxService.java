package dev.gustavogebhardt.hub.messaging.internal;

import dev.gustavogebhardt.hub.messaging.Outbox;
import dev.gustavogebhardt.hub.shared.HubProperties;
import dev.gustavogebhardt.hub.shared.Ids;
import java.time.Clock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OutboxService implements Outbox {

    private final OutboxRepository outboxRepository;
    private final IntegrationEventRepository events;
    private final HubProperties properties;
    private final Clock clock;

    public OutboxService(
            OutboxRepository outboxRepository,
            IntegrationEventRepository events,
            HubProperties properties,
            Clock clock
    ) {
        this.outboxRepository = outboxRepository;
        this.events = events;
        this.properties = properties;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void enqueue(String eventKey, String eventType, String payloadJson, String correlationId) {
        if (events.findByEventKey(eventKey).isPresent()) {
            return;
        }
        var now = clock.instant();
        events.save(new IntegrationEventEntity(
                Ids.uuid(),
                eventKey,
                eventType,
                payloadJson,
                correlationId,
                properties.processing().maxAttempts(),
                now
        ));
        outboxRepository.save(new OutboxMessage(Ids.uuid(), eventKey, eventType, payloadJson, now));
    }
}
