package dev.gustavogebhardt.hub.catalog;

import java.util.UUID;

public record OfferView(
        UUID id,
        String slug,
        String name,
        String headline,
        String description,
        int priceCents,
        String currency
) {
}
