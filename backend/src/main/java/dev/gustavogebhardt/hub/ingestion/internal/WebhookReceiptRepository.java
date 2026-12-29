package dev.gustavogebhardt.hub.ingestion.internal;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WebhookReceiptRepository extends JpaRepository<WebhookReceiptEntity, UUID> {

    Optional<WebhookReceiptEntity> findByProviderAndEventId(String provider, String eventId);
}
