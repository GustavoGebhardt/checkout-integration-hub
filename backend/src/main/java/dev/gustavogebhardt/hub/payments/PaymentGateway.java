package dev.gustavogebhardt.hub.payments;

public interface PaymentGateway {

    String providerName();

    CardToken tokenize(CardInput card);

    ChargeResult chargeCard(String orderCode, int amountCents, String currency, String paymentToken);

    ChargeResult createPix(String orderCode, int amountCents, String currency);

    record CardInput(String holder, String number, String expiry, String cvv) {
    }

    record CardToken(String token, String brand, String last4) {
    }

    record ChargeResult(
            String providerRef,
            String status,
            String pixCopyPaste,
            String cardBrand,
            String cardLast4
    ) {
    }
}
