package dev.gustavogebhardt.hub.messaging.internal;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface OutboxRepository extends JpaRepository<OutboxMessage, UUID> {

    Optional<OutboxMessage> findByEventKey(String eventKey);

    @Query(value = """
            SELECT * FROM outbox_messages
            WHERE status = 'PENDING'
            ORDER BY created_at
            LIMIT 20
            FOR UPDATE SKIP LOCKED
            """, nativeQuery = true)
    List<OutboxMessage> lockPending();
}
