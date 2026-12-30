package dev.gustavogebhardt.hub.fulfillment.internal;

import dev.gustavogebhardt.hub.fulfillment.CrmClient;
import dev.gustavogebhardt.hub.fulfillment.EmailClient;
import dev.gustavogebhardt.hub.fulfillment.InvoiceIssuer;
import dev.gustavogebhardt.hub.messaging.IntegrationHandler;
import dev.gustavogebhardt.hub.messaging.StepFailedException;
import dev.gustavogebhardt.hub.shared.Ids;
import java.time.Clock;
import java.util.UUID;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Component
public class FulfillmentHandler implements IntegrationHandler {

    private static final int SIMULATED_EMAIL_FAILURES = 2;
    /** All the automatic attempts, so the event stops and only a replay delivers it. */
    private static final int SIMULATED_CRM_FAILURES = 5;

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

    /** Steps run in order, and a retry skips or safely repeats the ones that already finished. */
    @Override
    public void handle(String eventType, String eventKey, String payloadJson, int attempt) {
        JsonNode payload = jsonMapper.readTree(payloadJson);
        String scenario = payload.path("demoScenario").asString("SUCCESS");
        String name = payload.path("name").asString();
        String email = payload.path("email").asString();
        switch (eventType) {
            case "lead.captured" -> {
                step("CRM", () -> syncCrm(scenario, attempt, eventKey, email, name, "lead"));
                step("EMAIL", () -> sendEmailOnce(scenario, attempt, eventKey, email, "Recebemos seu interesse",
                        "Olá, " + name + ". Guardamos seu contato sobre o curso Integrações Confiáveis."));
            }
            case "payment.paid" -> {
                String orderCode = payload.path("publicCode").asString();
                UUID orderId = UUID.fromString(payload.path("orderId").asString());
                int amount = payload.path("amountCents").asInt();
                String currency = payload.path("currency").asString();
                step("CRM", () -> syncCrm(scenario, attempt, eventKey, email, name, CrmContactEntity.CUSTOMER));
                step("INVOICE", () -> invoiceIssuer.issue(orderId, orderCode, name, email, amount, currency));
                step("EMAIL", () -> sendEmailOnce(scenario, attempt, eventKey, email, "Pagamento confirmado · pedido " + orderCode,
                        "Olá, " + name + ". O pagamento do pedido " + orderCode + " foi confirmado. O recibo de demonstração já foi emitido."));
            }
            default -> throw new IllegalStateException("Tipo de evento não suportado: " + eventType);
        }
    }

    private static void step(String name, Runnable work) {
        try {
            work.run();
        } catch (RuntimeException ex) {
            throw new StepFailedException(name, ex);
        }
    }

    private void syncCrm(String scenario, int attempt, String eventKey, String email, String name, String stage) {
        if ("PERMANENT_FAILURE".equals(scenario) && attempt <= SIMULATED_CRM_FAILURES) {
            throw new IllegalStateException("Falha permanente simulada no CRM para " + eventKey);
        }
        crmClient.syncContact(eventKey, email, name, stage);
    }

    private void sendEmailOnce(String scenario, int attempt, String eventKey, String recipient, String subject, String body) {
        if (notifications.existsByEventKeyAndChannel(eventKey, NotificationEntity.EMAIL)) {
            return;
        }
        if ("TRANSIENT_FAILURE".equals(scenario) && attempt <= SIMULATED_EMAIL_FAILURES) {
            throw new IllegalStateException(
                    "Falha temporária simulada no envio de e-mail (" + attempt + "/" + SIMULATED_EMAIL_FAILURES + ")");
        }
        emailClient.send(recipient, subject, body);
        notifications.save(new NotificationEntity(Ids.uuid(), eventKey, recipient, subject, body, clock.instant()));
    }
}
