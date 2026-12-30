package dev.gustavogebhardt.hub.fulfillment.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sun.net.httpserver.HttpServer;
import dev.gustavogebhardt.hub.TestProperties;
import dev.gustavogebhardt.hub.fulfillment.CrmClient;
import dev.gustavogebhardt.hub.fulfillment.EmailClient;
import dev.gustavogebhardt.hub.fulfillment.InvoiceIssuer;
import java.net.InetSocketAddress;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.json.JsonMapper;

class FulfillmentHandlerTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-29T02:30:00Z"), ZoneOffset.UTC);
    private static final String KEY = "payment.paid:1";

    private final CrmClient crm = mock(CrmClient.class);
    private final EmailClient email = mock(EmailClient.class);
    private final InvoiceIssuer invoices = mock(InvoiceIssuer.class);
    private final NotificationRepository notifications = mock(NotificationRepository.class);
    private final FulfillmentHandler handler = new FulfillmentHandler(
            crm, email, invoices, notifications, JsonMapper.builder().build(), CLOCK);

    @Test
    void doesNotSendTheEmailAgainWhenTheEventIsRetried() {
        when(notifications.existsByEventKeyAndChannel(KEY, "email")).thenReturn(true);

        handler.handle("payment.paid", KEY, purchase("SUCCESS"), 2);

        verify(email, never()).send(any(), any(), any());
        verify(notifications, never()).save(any());
    }

    @Test
    void transientFailureHappensAtTheEmailStepForTheFirstTwoAttempts() {
        assertThatThrownBy(() -> handler.handle("payment.paid", KEY, purchase("TRANSIENT_FAILURE"), 2))
                .hasMessageContaining("(2/2)");
        verify(invoices).issue(any(), any(), any(), any(), anyInt(), any());
        verify(email, never()).send(any(), any(), any());

        handler.handle("payment.paid", KEY, purchase("TRANSIENT_FAILURE"), 3);
        verify(email).send(any(), any(), any());
    }

    @Test
    void aLateLeadEventDoesNotDowngradeACustomer() {
        CrmContactEntity contact = new CrmContactEntity(UUID.randomUUID(), "nina@example.com", "Nina", "customer", "crm_1", CLOCK.instant());

        contact.update("Nina Alves", "lead", CLOCK.instant());

        assertThat(contact.getStage()).isEqualTo("customer");
    }

    @Test
    void invoiceNumberUsesTheSaoPauloDate() {
        InvoiceRepository repository = mock(InvoiceRepository.class);
        new SimulatedInvoiceIssuer(repository, CLOCK)
                .issue(UUID.randomUUID(), "AURORA99", "Nina", "nina@example.com", 49700, "BRL");

        ArgumentCaptor<InvoiceEntity> invoice = ArgumentCaptor.forClass(InvoiceEntity.class);
        verify(repository).save(invoice.capture());
        assertThat(invoice.getValue()).extracting("number").isEqualTo("NF-20261228-AURORA99");
    }

    @Test
    void httpCrmReceivesTheEventKeyAsIdempotencyKey() throws Exception {
        AtomicReference<String> received = new AtomicReference<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            received.set(exchange.getRequestHeaders().getFirst("Idempotency-Key"));
            exchange.sendResponseHeaders(204, -1);
            exchange.close();
        });
        server.start();
        try {
            String url = "http://127.0.0.1:" + server.getAddress().getPort() + "/";
            new HttpCrmClient(TestProperties.hub(true, "http://localhost:3000", url), JsonMapper.builder().build())
                    .syncContact(KEY, "nina@example.com", "Nina", "customer");
        } finally {
            server.stop(0);
        }
        assertThat(received.get()).isEqualTo(KEY);
    }

    private static String purchase(String scenario) {
        return """
                {"orderId":"44444444-4444-4444-4444-444444444401","publicCode":"AURORA01","name":"Nina",
                 "email":"nina@example.com","amountCents":49700,"currency":"BRL","demoScenario":"%s"}
                """.formatted(scenario);
    }
}
