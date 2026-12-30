package dev.gustavogebhardt.hub.messaging.internal;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface IntegrationEventRepository extends JpaRepository<IntegrationEventEntity, UUID> {

    boolean existsByEventKey(String eventKey);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT e FROM IntegrationEventEntity e WHERE e.eventKey = :eventKey")
    Optional<IntegrationEventEntity> lockByEventKey(@Param("eventKey") String eventKey);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT e FROM IntegrationEventEntity e WHERE e.id = :id")
    Optional<IntegrationEventEntity> lockById(@Param("id") UUID id);

    @Query(value = """
            SELECT * FROM integration_events
            WHERE status IN ('QUEUED', 'RETRYING', 'PROCESSING')
              AND updated_at < :idleSince
              AND (next_attempt_at IS NULL OR next_attempt_at <= :now)
            ORDER BY updated_at
            LIMIT 50
            FOR UPDATE SKIP LOCKED
            """, nativeQuery = true)
    List<IntegrationEventEntity> lockStalled(@Param("idleSince") Instant idleSince, @Param("now") Instant now);

    @Query("""
            SELECT e FROM IntegrationEventEntity e
            WHERE (:status IS NULL OR e.status = :status)
              AND (:type IS NULL OR e.eventType = :type)
            """)
    Page<IntegrationEventEntity> search(@Param("status") String status, @Param("type") String type, Pageable pageable);

    List<IntegrationEventEntity> findByCreatedAtGreaterThanEqualOrderByCreatedAtDesc(Instant from, Limit limit);

    List<IntegrationEventEntity> findByStatusOrderByCreatedAtDesc(String status, Limit limit);

    long countByStatus(String status);
}
