package dev.gustavogebhardt.hub.ingestion.internal;

import dev.gustavogebhardt.hub.commerce.CommerceApi;
import dev.gustavogebhardt.hub.shared.ApiException;
import dev.gustavogebhardt.hub.shared.HubProperties;
import dev.gustavogebhardt.hub.shared.Ids;
import dev.gustavogebhardt.hub.shared.WebhookSignatures;
import java.time.Clock;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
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
        if (!WebhookSignatures.matches(properties.webhookSecret(), rawBody, signature)) {
            throw ApiException.unauthorized("Assinatura do webhook inválida.");
        }
        JsonNode node = jsonMapper.readTree(rawBody);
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
        JsonNode node = jsonMapper.readTree(rawBody);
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
        var existing = receipts.findByProviderAndEventId(provider, eventId);
        if (existing.isPresent()) {
            return new WebhookAck(eventId, "DUPLICATE", true);
        }
        WebhookReceiptEntity receipt = new WebhookReceiptEntity(Ids.uuid(), provider, eventId, type, rawBody, clock.instant());
        try {
            receipts.saveAndFlush(receipt);
        } catch (DataIntegrityViolationException ex) {
            return new WebhookAck(eventId, "DUPLICATE", true);
        }
        if ("payment.paid".equals(type) || "payment.failed".equals(type)) {
            commerceApi.applyPaymentEvent(provider, providerRef, type, eventId);
        }
        receipt.markProcessed(clock.instant());
        return new WebhookAck(eventId, "PROCESSED", false);
    }

    private static String text(JsonNode node, String field, String fallback) {
        JsonNode value = node.get(field);
        if (value == null || value.asString().isBlank()) {
            return fallback;
        }
        return value.asString();
    }

    public record WebhookAck(String eventId, String status, boolean duplicate) {
    }
}
