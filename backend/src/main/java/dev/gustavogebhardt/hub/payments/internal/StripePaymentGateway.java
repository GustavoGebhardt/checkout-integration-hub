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
import java.util.Base64;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Service
@ConditionalOnExpression("T(org.springframework.util.StringUtils).hasText('${hub.stripe.secret-key:}')")
public class StripePaymentGateway implements PaymentGateway {

    private final HubProperties properties;
    private final JsonMapper jsonMapper;
    private final HttpClient httpClient = HttpClient.newHttpClient();

    public StripePaymentGateway(HubProperties properties, JsonMapper jsonMapper) {
        this.properties = properties;
        this.jsonMapper = jsonMapper;
    }

    @Override
    public String providerName() {
        return "stripe";
    }

    @Override
    public CardToken tokenize(CardInput card) {
        throw ApiException.badRequest(
                "TOKENIZE_NOT_SUPPORTED",
                "No modo Stripe o cartão é tokenizado pelo Stripe.js. Esta API não recebe número de cartão."
        );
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
                    .header("Authorization", "Basic " + basic)
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(form))
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            JsonNode node = jsonMapper.readTree(response.body());
            if (response.statusCode() >= 400) {
                String message = node.path("error").path("message").asString("Falha no provedor de pagamento.");
                throw ApiException.badRequest("PAYMENT_PROVIDER", message);
            }
            return node;
        } catch (ApiException ex) {
            throw ex;
        } catch (Exception ex) {
            throw ApiException.badRequest("PAYMENT_PROVIDER", "Não foi possível falar com o provedor de pagamento.");
        }
    }

    private static String url(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
