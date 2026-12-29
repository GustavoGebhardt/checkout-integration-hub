package dev.gustavogebhardt.hub.messaging.internal;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface IntegrationEventRepository extends JpaRepository<IntegrationEventEntity, UUID> {

    Optional<IntegrationEventEntity> findByEventKey(String eventKey);

    @Query("""
            SELECT e FROM IntegrationEventEntity e
            WHERE (:status IS NULL OR e.status = :status)
              AND (:type IS NULL OR e.eventType = :type)
            """)
    Page<IntegrationEventEntity> search(@Param("status") String status, @Param("type") String type, Pageable pageable);

    long countByStatus(String status);
}
