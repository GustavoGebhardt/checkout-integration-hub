package dev.gustavogebhardt.hub.ingestion.internal;

import java.time.Instant;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface WebhookReceiptRepository extends JpaRepository<WebhookReceiptEntity, UUID> {

    /**
     * Returns 0 when the event was already received. The receipt commits together with the effects of
     * the event, so it is stored as processed. Catching a unique violation instead would not work:
     * PostgreSQL aborts the transaction on the first error.
     */
    @Modifying
    @Query(value = """
            INSERT INTO webhook_receipts (id, provider, event_id, event_type, payload, status, received_at, processed_at)
            VALUES (:id, :provider, :eventId, :eventType, :payload, 'PROCESSED', :now, :now)
            ON CONFLICT (provider, event_id) DO NOTHING
            """, nativeQuery = true)
    int insertIfAbsent(
            @Param("id") UUID id,
            @Param("provider") String provider,
            @Param("eventId") String eventId,
            @Param("eventType") String eventType,
            @Param("payload") String payload,
            @Param("now") Instant now
    );
}
