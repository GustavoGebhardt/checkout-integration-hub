package dev.gustavogebhardt.hub.fulfillment.internal;

import dev.gustavogebhardt.hub.fulfillment.CrmClient;
import dev.gustavogebhardt.hub.shared.HubProperties;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
@ConditionalOnProperty(prefix = "hub.integrations", name = "crm-mode", havingValue = "http")
public class HttpCrmClient implements CrmClient {

    private final HubProperties properties;
    private final JsonMapper jsonMapper;
    private final HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    public HttpCrmClient(HubProperties properties, JsonMapper jsonMapper) {
        this.properties = properties;
        this.jsonMapper = jsonMapper;
    }

    @Override
    public void syncContact(String eventKey, String email, String name, String stage) {
        try {
            String body = jsonMapper.writeValueAsString(new CrmPayload(email, name, stage));
            HttpRequest request = HttpRequest.newBuilder(URI.create(properties.integrations().crmWebhookUrl()))
                    .timeout(Duration.ofSeconds(8))
                    .header("Content-Type", "application/json")
                    .header("Idempotency-Key", eventKey)
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 300) {
                throw new IllegalStateException("CRM respondeu " + response.statusCode());
            }
        } catch (IllegalStateException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalStateException("Falha ao sincronizar CRM: " + ex.getMessage(), ex);
        }
    }

    private record CrmPayload(String email, String name, String stage) {
    }
}
