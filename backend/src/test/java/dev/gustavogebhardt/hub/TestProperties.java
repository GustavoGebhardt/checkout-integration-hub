package dev.gustavogebhardt.hub;

import dev.gustavogebhardt.hub.shared.HubProperties;

public final class TestProperties {

    public static final String WEBHOOK_SECRET = "unit-test-webhook-secret";

    private TestProperties() {
    }

    public static HubProperties hub(boolean demoMode) {
        return hub(demoMode, "http://localhost:3000", "");
    }

    public static HubProperties hub(boolean demoMode, String frontendBaseUrl, String crmWebhookUrl) {
        return new HubProperties(
                demoMode,
                false,
                "unit-test-jwt-secret-with-32-chars!",
                WEBHOOK_SECRET,
                frontendBaseUrl,
                "http://localhost:8080",
                frontendBaseUrl,
                new HubProperties.Processing(3, 2, 30, 120, 1000),
                new HubProperties.Aws("us-east-1", "", "test", "test", "events", "events-dlq"),
                new HubProperties.Stripe("", "", ""),
                new HubProperties.Integrations("http", "simulated", "simulated", crmWebhookUrl, "", 587, "", "", "")
        );
    }
}
