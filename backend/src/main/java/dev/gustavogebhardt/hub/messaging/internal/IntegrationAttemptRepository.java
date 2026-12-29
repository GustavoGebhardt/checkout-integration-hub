package dev.gustavogebhardt.hub.messaging.internal;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IntegrationAttemptRepository extends JpaRepository<IntegrationAttemptEntity, UUID> {

    List<IntegrationAttemptEntity> findByEventIdOrderByAttemptNumberAsc(UUID eventId);
}
