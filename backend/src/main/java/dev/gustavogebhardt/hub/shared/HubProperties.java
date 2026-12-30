package dev.gustavogebhardt.hub.shared;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "hub")
public record HubProperties(
        boolean demoMode,
        boolean demoSeed,
        String jwtSecret,
        String webhookSecret,
        String corsOrigin,
        String publicBaseUrl,
        String frontendBaseUrl,
        Processing processing,
        Aws aws,
        Stripe stripe,
        Integrations integrations
) {
    public record Processing(int maxAttempts, int baseDelaySeconds, int maxDelaySeconds, int leaseSeconds, long pollIntervalMs) {
    }

    public record Aws(String region, String endpoint, String accessKey, String secretKey, String queue, String dlq) {
    }

    public record Stripe(String secretKey, String publishableKey, String webhookSecret) {
        public boolean enabled() {
            return secretKey != null && !secretKey.isBlank()
                    && webhookSecret != null && !webhookSecret.isBlank();
        }
    }

    public record Integrations(
            String crmMode,
            String emailMode,
            String invoiceMode,
            String crmWebhookUrl,
            String smtpHost,
            int smtpPort,
            String smtpUser,
            String smtpPassword,
            String emailFrom
    ) {
    }
}
