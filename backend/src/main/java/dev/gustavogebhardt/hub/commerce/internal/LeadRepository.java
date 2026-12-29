package dev.gustavogebhardt.hub.commerce.internal;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LeadRepository extends JpaRepository<LeadEntity, UUID> {
}
