package dev.gustavogebhardt.hub.payments.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.gustavogebhardt.hub.TestProperties;
import dev.gustavogebhardt.hub.shared.ApiException;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class PaymentGatewaysTest {

    private static final String TOKEN = "sbx1.visa.4242.ok.abc12345";

    @Test
    void sandboxApprovesPaymentsOnlyInDemoMode() {
        assertThat(new SandboxPaymentGateway(TestProperties.hub(true)).chargeCard("A", 100, "BRL", TOKEN).status()).isEqualTo("PAID");

        SandboxPaymentGateway hosted = new SandboxPaymentGateway(TestProperties.hub(false));
        assertThatThrownBy(() -> hosted.chargeCard("A", 100, "BRL", TOKEN)).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> hosted.createPix("A", 100, "BRL")).isInstanceOf(ApiException.class);
    }

    @Test
    void onlyStripeCardErrorsReachTheBuyer() {
        JsonMapper mapper = JsonMapper.builder().build();
        assertThat(StripePaymentGateway.customerMessage(mapper.readTree(
                "{\"error\":{\"type\":\"card_error\",\"message\":\"Your card was declined.\"}}"))).isEqualTo("Your card was declined.");
        assertThat(StripePaymentGateway.customerMessage(mapper.readTree(
                "{\"error\":{\"type\":\"invalid_request_error\",\"message\":\"Invalid API Key provided\"}}")))
                .doesNotContain("API Key");
    }
}
