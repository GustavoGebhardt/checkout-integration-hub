package dev.gustavogebhardt.hub.fulfillment.internal;

import dev.gustavogebhardt.hub.fulfillment.CrmClient;
import dev.gustavogebhardt.hub.fulfillment.EmailClient;
import dev.gustavogebhardt.hub.fulfillment.InvoiceIssuer;
import dev.gustavogebhardt.hub.messaging.IntegrationHandler;
import dev.gustavogebhardt.hub.shared.Ids;
import java.time.Clock;
import java.util.UUID;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Component
public class FulfillmentHandler implements IntegrationHandler {

    private final CrmClient crmClient;
    private final EmailClient emailClient;
    private final InvoiceIssuer invoiceIssuer;
    private final NotificationRepository notifications;
    private final JsonMapper jsonMapper;
    private final Clock clock;

    public FulfillmentHandler(
            CrmClient crmClient,
            EmailClient emailClient,
            InvoiceIssuer invoiceIssuer,
            NotificationRepository notifications,
            JsonMapper jsonMapper,
            Clock clock
    ) {
        this.crmClient = crmClient;
        this.emailClient = emailClient;
        this.invoiceIssuer = invoiceIssuer;
        this.notifications = notifications;
        this.jsonMapper = jsonMapper;
        this.clock = clock;
    }

    @Override
    public void handle(String eventType, String eventKey, String payloadJson) {
        JsonNode payload = jsonMapper.readTree(payloadJson);
        String scenario = payload.path("demoScenario").asString("SUCCESS");
        maybeFail(scenario, eventKey);
        if ("lead.captured".equals(eventType)) {
            String name = payload.path("name").asString();
            String email = payload.path("email").asString();
            crmClient.syncContact(email, name, "lead");
            String subject = "Recebemos seu interesse";
            String body = "Olá, " + name + ". Guardamos seu contato sobre o curso Integrações Confiáveis.";
            emailClient.send(email, subject, body);
            notifications.save(new NotificationEntity(Ids.uuid(), eventKey, email, subject, body, clock.instant()));
            return;
        }
        if ("payment.paid".equals(eventType)) {
            String name = payload.path("name").asString();
            String email = payload.path("email").asString();
            String orderCode = payload.path("publicCode").asString();
            UUID orderId = UUID.fromString(payload.path("orderId").asString());
            int amount = payload.path("amountCents").asInt();
            String currency = payload.path("currency").asString();
            crmClient.syncContact(email, name, "customer");
            invoiceIssuer.issue(orderId, orderCode, name, email, amount, currency);
            String subject = "Pagamento confirmado · pedido " + orderCode;
            String body = "Olá, " + name + ". O pagamento do pedido " + orderCode + " foi confirmado. O recibo de demonstração já foi emitido.";
            emailClient.send(email, subject, body);
            notifications.save(new NotificationEntity(Ids.uuid(), eventKey, email, subject, body, clock.instant()));
            return;
        }
        throw new IllegalStateException("Tipo de evento não suportado: " + eventType);
    }

    private void maybeFail(String scenario, String eventKey) {
        if ("PERMANENT_FAILURE".equals(scenario)) {
            throw new IllegalStateException("Falha permanente simulada no CRM para " + eventKey);
        }
        if ("TRANSIENT_FAILURE".equals(scenario)) {
            // Fail the first two deliveries. The consumer attempt count is not visible here,
            // so the failure is keyed by a process-local counter stored on the thread of retries.
            int failures = TransientFailures.increment(eventKey);
            if (failures <= 2) {
                throw new IllegalStateException("Falha temporária simulada no envio de e-mail (" + failures + "/2)");
            }
        }
    }

    static final class TransientFailures {
        private static final java.util.concurrent.ConcurrentHashMap<String, Integer> COUNTS = new java.util.concurrent.ConcurrentHashMap<>();

        static int increment(String key) {
            return COUNTS.merge(key, 1, Integer::sum);
        }
    }
}
