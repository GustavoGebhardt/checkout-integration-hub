package dev.gustavogebhardt.hub.fulfillment.internal;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationRepository extends JpaRepository<NotificationEntity, UUID> {

    boolean existsByEventKeyAndChannel(String eventKey, String channel);
}
