package dev.gustavogebhardt.hub.shared;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class SecretGuardTest {

    @Test
    void refusesDemoPlaceholdersOutsideTheDemoProfile() {
        assertThatThrownBy(() -> SecretGuard.requireSecret("JWT_SECRET", SecretGuard.DEMO_JWT, false, 32))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("demo placeholder");
    }

    @Test
    void allowsDemoPlaceholdersOnTheDemoProfile() {
        assertThatCode(() -> SecretGuard.requireSecret("JWT_SECRET", SecretGuard.DEMO_JWT, true, 32))
                .doesNotThrowAnyException();
    }

    @Test
    void acceptsAStrongSecretOutsideDemo() {
        assertThatCode(() -> SecretGuard.requireSecret("JWT_SECRET", "hosted-demo-jwt-secret-value-32b", false, 32))
                .doesNotThrowAnyException();
    }

    @Test
    void refusesAStripeKeyWithoutItsWebhookSecret() {
        assertThatThrownBy(() -> SecretGuard.requireStripeWebhookSecret(new HubProperties.Stripe("sk_test_x", "pk_test_x", "")))
                .hasMessageContaining("STRIPE_WEBHOOK_SECRET");
        assertThatCode(() -> SecretGuard.requireStripeWebhookSecret(new HubProperties.Stripe("", "", "")))
                .doesNotThrowAnyException();
    }
}
