package dev.gustavogebhardt.hub.catalog.internal;

import dev.gustavogebhardt.hub.catalog.CatalogApi;
import dev.gustavogebhardt.hub.catalog.OfferView;
import dev.gustavogebhardt.hub.shared.ApiException;
import org.springframework.stereotype.Service;

@Service
public class CatalogService implements CatalogApi {

    private final OfferRepository offers;

    public CatalogService(OfferRepository offers) {
        this.offers = offers;
    }

    @Override
    public OfferView activeOffer() {
        OfferEntity offer = offers.findFirstByActiveTrue()
                .orElseThrow(() -> ApiException.notFound("Nenhuma oferta ativa."));
        return new OfferView(
                offer.getId(),
                offer.getSlug(),
                offer.getName(),
                offer.getHeadline(),
                offer.getDescription(),
                offer.getPriceCents(),
                offer.getCurrency()
        );
    }
}
