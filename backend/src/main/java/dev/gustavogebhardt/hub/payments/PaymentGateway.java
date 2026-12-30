package dev.gustavogebhardt.hub.payments;

public interface PaymentGateway {

    String providerName();

    ChargeResult chargeCard(String orderCode, int amountCents, String currency, String paymentToken);

    ChargeResult createPix(String orderCode, int amountCents, String currency);

    record ChargeResult(
            String providerRef,
            String status,
            String pixCopyPaste,
            String cardBrand,
            String cardLast4
    ) {
    }
}
