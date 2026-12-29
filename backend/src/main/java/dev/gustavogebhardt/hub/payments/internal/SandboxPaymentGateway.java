package dev.gustavogebhardt.hub.payments.internal;

import dev.gustavogebhardt.hub.payments.PaymentGateway;
import dev.gustavogebhardt.hub.shared.ApiException;
import dev.gustavogebhardt.hub.shared.Ids;
import java.time.Clock;
import java.util.UUID;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@ConditionalOnProperty(prefix = "hub.stripe", name = "secret-key", havingValue = "", matchIfMissing = true)
public class SandboxPaymentGateway implements PaymentGateway {

    private final SandboxTokenRepository tokens;
    private final Clock clock;

    public SandboxPaymentGateway(SandboxTokenRepository tokens, Clock clock) {
        this.tokens = tokens;
        this.clock = clock;
    }

    @Override
    public String providerName() {
        return "sandbox";
    }

    @Override
    @Transactional
    public CardToken tokenize(CardInput card) {
        String digits = CardRules.digits(card.number());
        if (!CardRules.luhn(digits)) {
            throw ApiException.badRequest("INVALID_CARD", "Número de cartão inválido.");
        }
        if (card.cvv() == null || !card.cvv().matches("\\d{3,4}")) {
            throw ApiException.badRequest("INVALID_CARD", "CVV inválido.");
        }
        if (card.expiry() == null || !card.expiry().matches("(0[1-9]|1[0-2])/\\d{2}")) {
            throw ApiException.badRequest("INVALID_CARD", "Validade inválida. Use MM/AA.");
        }
        String last4 = digits.substring(digits.length() - 4);
        boolean decline = "0002".equals(last4) || digits.endsWith("0002");
        String token = Ids.token();
        tokens.save(new SandboxTokenEntity(token, CardRules.brand(digits), last4, decline, clock.instant().plusSeconds(900)));
        return new CardToken(token, CardRules.brand(digits), last4);
    }

    @Override
    @Transactional
    public ChargeResult chargeCard(String orderCode, int amountCents, String currency, String paymentToken) {
        SandboxTokenEntity token = tokens.findById(paymentToken)
                .orElseThrow(() -> ApiException.badRequest("INVALID_TOKEN", "Token de pagamento inválido ou expirado."));
        if (token.getExpiresAt().isBefore(clock.instant())) {
            throw ApiException.badRequest("INVALID_TOKEN", "Token de pagamento inválido ou expirado.");
        }
        tokens.delete(token);
        String ref = "sbx_" + UUID.randomUUID().toString().substring(0, 12);
        if (token.isDecline()) {
            return new ChargeResult(ref, "FAILED", null, token.getBrand(), token.getLast4());
        }
        return new ChargeResult(ref, "PAID", null, token.getBrand(), token.getLast4());
    }

    @Override
    public ChargeResult createPix(String orderCode, int amountCents, String currency) {
        String ref = "pix_" + UUID.randomUUID().toString().substring(0, 12);
        String copy = "00020126580014BR.GOV.BCB.PIX0136" + ref + "520400005303986540" + amountCents + "5802BR5920AURORA DEMO HUB6009SAO PAULO62070503***6304ABCD";
        return new ChargeResult(ref, "PENDING", copy, null, null);
    }
}
