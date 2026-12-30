package dev.gustavogebhardt.hub.shared;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class WebhookSignaturesTest {

    @Test
    void acceptsMatchingSandboxSignature() {
        String payload = "{\"id\":\"evt_1\"}";
        String signature = "sha256=" + WebhookSignatures.hmacSha256Hex("secret", payload);
        assertThat(WebhookSignatures.matches("secret", payload, signature)).isTrue();
        assertThat(WebhookSignatures.matches("secret", payload, "sha256=deadbeef")).isFalse();
    }

    @Test
    void acceptsStripeSignatureInsideTolerance() {
        String payload = "{\"id\":\"evt_stripe\"}";
        Instant now = Instant.parse("2026-12-29T03:00:00Z");
        String signed = now.getEpochSecond() + "." + payload;
        String header = "t=" + now.getEpochSecond() + ",v1=" + WebhookSignatures.hmacSha256Hex("whsec", signed);
        assertThat(WebhookSignatures.stripeMatches("whsec", payload, header, now, 300)).isTrue();
        assertThat(WebhookSignatures.stripeMatches("whsec", payload, header, now.plusSeconds(1000), 300)).isFalse();
    }

    @Test
    void acceptsAnyV1SignatureWhileTheStripeSecretIsRotated() {
        String payload = "{\"id\":\"evt_stripe\"}";
        Instant now = Instant.parse("2026-12-29T03:00:00Z");
        String valid = WebhookSignatures.hmacSha256Hex("new-secret", now.getEpochSecond() + "." + payload);
        String header = "t=" + now.getEpochSecond() + ",v1=" + "0".repeat(64) + ",v1=" + valid;
        assertThat(WebhookSignatures.stripeMatches("new-secret", payload, header, now, 300)).isTrue();
        assertThat(WebhookSignatures.stripeMatches("other-secret", payload, header, now, 300)).isFalse();
    }
}
