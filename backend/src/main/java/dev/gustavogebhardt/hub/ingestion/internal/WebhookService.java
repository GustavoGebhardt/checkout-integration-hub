package dev.gustavogebhardt.hub.ingestion.internal;

import dev.gustavogebhardt.hub.commerce.CommerceApi;
import dev.gustavogebhardt.hub.shared.ApiException;
import dev.gustavogebhardt.hub.shared.HubProperties;
import dev.gustavogebhardt.hub.shared.Ids;
import dev.gustavogebhardt.hub.shared.WebhookSignatures;
import java.time.Clock;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Service
public class WebhookService {

    private final WebhookReceiptRepository receipts;
    private final CommerceApi commerceApi;
    private final HubProperties properties;
    private final Clock clock;
    private final JsonMapper jsonMapper;

    public WebhookService(
            WebhookReceiptRepository receipts,
            CommerceApi commerceApi,
            HubProperties properties,
            Clock clock,
            JsonMapper jsonMapper
    ) {
        this.receipts = receipts;
        this.commerceApi = commerceApi;
        this.properties = properties;
        this.clock = clock;
        this.jsonMapper = jsonMapper;
    }

    @Transactional
    public WebhookAck acceptSandbox(String rawBody, String signature, String eventIdHeader) {
        if (!properties.demoMode()) {
            throw ApiException.forbidden("O webhook de demonstração está desligado.");
        }
        if (!WebhookSignatures.matches(properties.webhookSecret(), rawBody, signature)) {
            throw ApiException.unauthorized("Assinatura do webhook inválida.");
        }
        JsonNode node = parse(rawBody);
        String eventId = text(node, "id", eventIdHeader);
        String type = text(node, "type", null);
        String providerRef = text(node, "providerRef", null);
        if (eventId == null || type == null || providerRef == null) {
            throw ApiException.badRequest("INVALID_EVENT", "Evento de webhook incompleto.");
        }
        return accept("sandbox", eventId, type, rawBody, providerRef);
    }

    @Transactional
    public WebhookAck acceptStripe(String rawBody, String signature) {
        if (!properties.stripe().enabled()) {
            throw ApiException.badRequest("STRIPE_DISABLED", "O adaptador Stripe não está ativo.");
        }
        if (!WebhookSignatures.stripeMatches(properties.stripe().webhookSecret(), rawBody, signature, clock.instant(), 300)) {
            throw ApiException.unauthorized("Assinatura Stripe inválida.");
        }
        JsonNode node = parse(rawBody);
        String eventId = node.path("id").asString(null);
        String type = node.path("type").asString(null);
        String providerRef = node.path("data").path("object").path("id").asString(null);
        if (eventId == null || type == null || providerRef == null) {
            throw ApiException.badRequest("INVALID_EVENT", "Evento Stripe incompleto.");
        }
        String mapped = switch (type) {
            case "payment_intent.succeeded" -> "payment.paid";
            case "payment_intent.payment_failed" -> "payment.failed";
            default -> type;
        };
        return accept("stripe", eventId, mapped, rawBody, providerRef);
    }

    private WebhookAck accept(String provider, String eventId, String type, String rawBody, String providerRef) {
        // A concurrent delivery of the same event waits here until the first one commits or rolls back.
        Instant now = clock.instant();
        if (receipts.insertIfAbsent(Ids.uuid(), provider, eventId, type, rawBody, now) == 0) {
            return new WebhookAck(eventId, "DUPLICATE", true);
        }
        if ("payment.paid".equals(type) || "payment.failed".equals(type)) {
            commerceApi.applyPaymentEvent(provider, providerRef, type);
        }
        return new WebhookAck(eventId, "PROCESSED", false);
    }

    private JsonNode parse(String rawBody) {
        try {
            return jsonMapper.readTree(rawBody);
        } catch (JacksonException ex) {
            throw ApiException.badRequest("INVALID_EVENT", "O corpo do webhook não é um JSON válido.");
        }
    }

    private static String text(JsonNode node, String field, String fallback) {
        String value = node.path(field).asString(null);
        return value == null || value.isBlank() ? fallback : value;
    }

    public record WebhookAck(String eventId, String status, boolean duplicate) {
    }
}
