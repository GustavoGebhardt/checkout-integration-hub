package dev.gustavogebhardt.hub.catalog.internal;

import dev.gustavogebhardt.hub.catalog.CatalogApi;
import dev.gustavogebhardt.hub.catalog.OfferView;
import dev.gustavogebhardt.hub.shared.HubProperties;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/catalog")
public class CatalogController {

    private final CatalogApi catalogApi;
    private final HubProperties properties;

    public CatalogController(CatalogApi catalogApi, HubProperties properties) {
        this.catalogApi = catalogApi;
        this.properties = properties;
    }

    @GetMapping("/offer")
    public OfferResponse offer() {
        OfferView offer = catalogApi.activeOffer();
        boolean stripe = properties.stripe().enabled();
        return new OfferResponse(
                offer,
                properties.demoMode(),
                stripe ? "stripe" : "sandbox",
                stripe ? properties.stripe().publishableKey() : null
        );
    }

    public record OfferResponse(OfferView offer, boolean demoMode, String paymentMode, String stripePublishableKey) {
    }
}
