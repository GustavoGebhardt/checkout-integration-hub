package dev.gustavogebhardt.hub.commerce.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "leads")
public class LeadEntity {

    @Id
    private UUID id;
    private String name;
    private String email;
    private String phone;
    private String source;
    private boolean consent;
    @Column(name = "created_at")
    private Instant createdAt;

    protected LeadEntity() {
    }

    public LeadEntity(UUID id, String name, String email, String phone, String source, boolean consent, Instant createdAt) {
        this.id = id;
        this.name = name;
        this.email = email;
        this.phone = phone;
        this.source = source;
        this.consent = consent;
        this.createdAt = createdAt;
    }

    public UUID getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getEmail() {
        return email;
    }

    public String getPhone() {
        return phone;
    }

    public String getSource() {
        return source;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
