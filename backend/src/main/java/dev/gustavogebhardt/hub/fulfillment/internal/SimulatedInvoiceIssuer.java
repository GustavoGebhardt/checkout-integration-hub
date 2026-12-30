package dev.gustavogebhardt.hub.fulfillment.internal;

import dev.gustavogebhardt.hub.fulfillment.InvoiceIssuer;
import dev.gustavogebhardt.hub.shared.Ids;
import java.time.Clock;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class SimulatedInvoiceIssuer implements InvoiceIssuer {

    private final InvoiceRepository invoices;
    private final Clock clock;

    public SimulatedInvoiceIssuer(InvoiceRepository invoices, Clock clock) {
        this.invoices = invoices;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void issue(UUID orderId, String orderCode, String customerName, String customerEmail, int amountCents, String currency) {
        if (invoices.existsByOrderId(orderId)) {
            return;
        }
        String number = "NF-" + clock.instant().atZone(ZoneId.of("America/Sao_Paulo")).format(DateTimeFormatter.ofPattern("yyyyMMdd")) + "-" + orderCode;
        String body = """
                Recibo de demonstração
                Pedido: %s
                Cliente: %s <%s>
                Valor: %d %s
                Este documento é fictício e faz parte de um projeto pessoal de demonstração.
                """.formatted(orderCode, customerName, customerEmail, amountCents, currency);
        invoices.save(new InvoiceEntity(Ids.uuid(), orderId, number, amountCents, currency, body, clock.instant()));
    }
}
