package dev.gustavogebhardt.hub.commerce.internal;

import dev.gustavogebhardt.hub.shared.HubProperties;
import dev.gustavogebhardt.hub.shared.WebhookSignatures;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
public class SandboxWebhookClient {

    private static final Logger log = LoggerFactory.getLogger(SandboxWebhookClient.class);

    private final HubProperties properties;
    private final JsonMapper jsonMapper;
    private final HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();

    public SandboxWebhookClient(HubProperties properties, JsonMapper jsonMapper) {
        this.properties = properties;
        this.jsonMapper = jsonMapper;
    }

    public void dispatch(String providerRef, String type, String orderCode) {
        if (!"sandbox".equals(providerNameSafe())) {
            return;
        }
        try {
            String eventId = "evt_" + UUID.randomUUID().toString().replace("-", "");
            String payload = jsonMapper.writeValueAsString(new SandboxEvent(eventId, type, providerRef, orderCode));
            String signature = "sha256=" + WebhookSignatures.hmacSha256Hex(properties.webhookSecret(), payload);
            HttpRequest request = HttpRequest.newBuilder(URI.create(properties.publicBaseUrl() + "/api/webhooks/sandbox"))
                    .timeout(Duration.ofSeconds(5))
                    .header("Content-Type", "application/json")
                    .header("X-Hub-Event-Id", eventId)
                    .header("X-Hub-Signature", signature)
                    .POST(HttpRequest.BodyPublishers.ofString(payload))
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 300) {
                log.warn("Sandbox webhook returned {}", response.statusCode());
            }
        } catch (Exception ex) {
            log.warn("Sandbox webhook dispatch failed: {}", ex.getMessage());
        }
    }

    private String providerNameSafe() {
        return properties.stripe().enabled() ? "stripe" : "sandbox";
    }

    public record SandboxEvent(String id, String type, String providerRef, String orderCode) {
    }
}
