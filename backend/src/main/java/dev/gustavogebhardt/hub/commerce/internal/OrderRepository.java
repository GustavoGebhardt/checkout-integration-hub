package dev.gustavogebhardt.hub.commerce.internal;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderRepository extends JpaRepository<OrderEntity, UUID> {

    Optional<OrderEntity> findByPublicCode(String publicCode);

    long countByStatus(String status);

    List<OrderEntity> findTop8ByOrderByCreatedAtDesc();
}
