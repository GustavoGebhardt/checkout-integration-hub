package dev.gustavogebhardt.hub.payments.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "sandbox_tokens")
public class SandboxTokenEntity {

    @Id
    private String token;
    private String brand;
    private String last4;
    private boolean decline;
    @Column(name = "expires_at")
    private Instant expiresAt;

    protected SandboxTokenEntity() {
    }

    public SandboxTokenEntity(String token, String brand, String last4, boolean decline, Instant expiresAt) {
        this.token = token;
        this.brand = brand;
        this.last4 = last4;
        this.decline = decline;
        this.expiresAt = expiresAt;
    }

    public String getToken() {
        return token;
    }

    public String getBrand() {
        return brand;
    }

    public String getLast4() {
        return last4;
    }

    public boolean isDecline() {
        return decline;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }
}
