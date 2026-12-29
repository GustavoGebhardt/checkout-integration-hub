package dev.gustavogebhardt.hub.payments.internal;

import dev.gustavogebhardt.hub.payments.PaymentGateway;
import dev.gustavogebhardt.hub.shared.ApiException;
import java.util.UUID;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

@Service
@ConditionalOnProperty(prefix = "hub.stripe", name = "secret-key", havingValue = "", matchIfMissing = true)
public class SandboxPaymentGateway implements PaymentGateway {


    @Override
    public String providerName() {
        return "sandbox";
    }

    @Override
    public CardToken tokenize(CardInput card) {
        throw ApiException.badRequest(
                "CARD_DATA_REJECTED",
                "O cartão é tokenizado no navegador. Esta API não recebe número nem CVV."
        );
    }

    @Override
    public ChargeResult chargeCard(String orderCode, int amountCents, String currency, String paymentToken) {
        SandboxTokens.Parsed token = SandboxTokens.parse(paymentToken);
        String ref = "sbx_" + UUID.randomUUID().toString().substring(0, 12);
        if (token.decline()) {
            return new ChargeResult(ref, "FAILED", null, token.brand(), token.last4());
        }
        return new ChargeResult(ref, "PAID", null, token.brand(), token.last4());
    }

    @Override
    public ChargeResult createPix(String orderCode, int amountCents, String currency) {
        String ref = "pix_" + UUID.randomUUID().toString().substring(0, 12);
        String copy = "00020126580014BR.GOV.BCB.PIX0136" + ref + "520400005303986540" + amountCents + "5802BR5920AURORA DEMO HUB6009SAO PAULO62070503***6304ABCD";
        return new ChargeResult(ref, "PENDING", copy, null, null);
    }
}
