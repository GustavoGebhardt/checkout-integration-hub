package dev.gustavogebhardt.hub.fulfillment.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "crm_contacts")
public class CrmContactEntity {

    static final String CUSTOMER = "customer";

    @Id
    private UUID id;
    private String email;
    private String name;
    private String stage;
    @Column(name = "external_id")
    private String externalId;
    @Column(name = "updated_at")
    private Instant updatedAt;

    protected CrmContactEntity() {
    }

    public CrmContactEntity(UUID id, String email, String name, String stage, String externalId, Instant updatedAt) {
        this.id = id;
        this.email = email;
        this.name = name;
        this.stage = stage;
        this.externalId = externalId;
        this.updatedAt = updatedAt;
    }

    /** A lead event can arrive after the purchase, so a customer never goes back to lead. */
    public void update(String name, String stage, Instant updatedAt) {
        this.name = name;
        if (!CUSTOMER.equals(this.stage)) {
            this.stage = stage;
        }
        this.updatedAt = updatedAt;
    }

    public String getStage() {
        return stage;
    }

    public String getEmail() {
        return email;
    }
}
