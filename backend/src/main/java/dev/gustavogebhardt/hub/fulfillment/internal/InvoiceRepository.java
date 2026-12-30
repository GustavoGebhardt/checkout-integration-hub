package dev.gustavogebhardt.hub.fulfillment.internal;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InvoiceRepository extends JpaRepository<InvoiceEntity, UUID> {

    boolean existsByOrderId(UUID orderId);
}
