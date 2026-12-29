package dev.gustavogebhardt.hub.fulfillment.internal;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CrmContactRepository extends JpaRepository<CrmContactEntity, UUID> {

    Optional<CrmContactEntity> findByEmailIgnoreCase(String email);
}
