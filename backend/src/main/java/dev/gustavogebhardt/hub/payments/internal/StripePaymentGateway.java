package dev.gustavogebhardt.hub.payments.internal;

import dev.gustavogebhardt.hub.payments.PaymentGateway;
import dev.gustavogebhardt.hub.shared.ApiException;
import dev.gustavogebhardt.hub.shared.HubProperties;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Service
@ConditionalOnExpression("T(org.springframework.util.StringUtils).hasText('${hub.stripe.secret-key:}')")
public class StripePaymentGateway implements PaymentGateway {

    private static final Logger log = LoggerFactory.getLogger(StripePaymentGateway.class);

    private final HubProperties properties;
    private final JsonMapper jsonMapper;
    private final HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    public StripePaymentGateway(HubProperties properties, JsonMapper jsonMapper) {
        this.properties = properties;
        this.jsonMapper = jsonMapper;
    }

    @Override
    public String providerName() {
        return "stripe";
    }

    @Override
    public ChargeResult chargeCard(String orderCode, int amountCents, String currency, String paymentToken) {
        String body = "amount=" + amountCents
                + "&currency=" + url(currency.toLowerCase())
                + "&confirm=true"
                + "&payment_method=" + url(paymentToken)
                + "&automatic_payment_methods[enabled]=true"
                + "&automatic_payment_methods[allow_redirects]=never"
                + "&metadata[order_code]=" + url(orderCode);
        JsonNode intent = post("/v1/payment_intents", body);
        String status = intent.path("status").asString();
        String mapped = "succeeded".equals(status) ? "PAID" : "PENDING";
        return new ChargeResult(intent.path("id").asString(), mapped, null, null, null);
    }

    @Override
    public ChargeResult createPix(String orderCode, int amountCents, String currency) {
        String body = "amount=" + amountCents
                + "&currency=" + url(currency.toLowerCase())
                + "&payment_method_types[]=pix"
                + "&metadata[order_code]=" + url(orderCode);
        JsonNode intent = post("/v1/payment_intents", body);
        String pix = intent.path("next_action").path("pix_display_qr_code").path("data").asString(null);
        return new ChargeResult(intent.path("id").asString(), "PENDING", pix, null, null);
    }

    private JsonNode post(String path, String form) {
        try {
            String basic = Base64.getEncoder().encodeToString((properties.stripe().secretKey() + ":").getBytes(StandardCharsets.UTF_8));
            HttpRequest request = HttpRequest.newBuilder(URI.create("https://api.stripe.com" + path))
                    .timeout(Duration.ofSeconds(15))
                    .header("Authorization", "Basic " + basic)
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(form))
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            JsonNode node = jsonMapper.readTree(response.body());
            if (response.statusCode() >= 400) {
                log.warn("Stripe returned {}: {}", response.statusCode(), node.path("error").path("message").asString(""));
                throw ApiException.badRequest("PAYMENT_PROVIDER", customerMessage(node));
            }
            return node;
        } catch (ApiException ex) {
            throw ex;
        } catch (Exception ex) {
            throw ApiException.badRequest("PAYMENT_PROVIDER", "Não foi possível falar com o provedor de pagamento.");
        }
    }

    /** Only card errors are written for the buyer. Others can describe keys or configuration. */
    static String customerMessage(JsonNode body) {
        JsonNode error = body.path("error");
        String fallback = "Não foi possível concluir o pagamento.";
        return "card_error".equals(error.path("type").asString("")) ? error.path("message").asString(fallback) : fallback;
    }

    private static String url(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
