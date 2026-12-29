package dev.gustavogebhardt.hub.catalog.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "offers")
public class OfferEntity {

    @Id
    private UUID id;
    private String slug;
    private String name;
    private String headline;
    @Column(columnDefinition = "TEXT")
    private String description;
    @Column(name = "price_cents")
    private int priceCents;
    private String currency;
    private boolean active;

    protected OfferEntity() {
    }

    public UUID getId() {
        return id;
    }

    public String getSlug() {
        return slug;
    }

    public String getName() {
        return name;
    }

    public String getHeadline() {
        return headline;
    }

    public String getDescription() {
        return description;
    }

    public int getPriceCents() {
        return priceCents;
    }

    public String getCurrency() {
        return currency;
    }

    public boolean isActive() {
        return active;
    }
}
