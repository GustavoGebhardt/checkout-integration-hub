package dev.gustavogebhardt.hub.catalog.internal;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OfferRepository extends JpaRepository<OfferEntity, UUID> {

    Optional<OfferEntity> findFirstByActiveTrue();
}
