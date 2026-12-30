package dev.gustavogebhardt.hub.messaging.internal;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IntegrationAttemptRepository extends JpaRepository<IntegrationAttemptEntity, UUID> {

    /** By time, because a manual retry starts counting attempts from one again. */
    List<IntegrationAttemptEntity> findByEventIdOrderByStartedAtAsc(UUID eventId);

    int countByEventId(UUID eventId);

    Optional<IntegrationAttemptEntity> findFirstByEventIdAndStatusOrderByStartedAtDesc(UUID eventId, String status);
}
