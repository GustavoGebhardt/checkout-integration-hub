package dev.gustavogebhardt.hub.payments.internal;

import org.springframework.data.jpa.repository.JpaRepository;

public interface SandboxTokenRepository extends JpaRepository<SandboxTokenEntity, String> {
}
