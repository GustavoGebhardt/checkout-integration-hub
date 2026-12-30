package dev.gustavogebhardt.hub.commerce.internal;

import dev.gustavogebhardt.hub.catalog.CatalogApi;
import dev.gustavogebhardt.hub.catalog.OfferView;
import dev.gustavogebhardt.hub.commerce.CommerceApi;
import dev.gustavogebhardt.hub.messaging.Outbox;
import dev.gustavogebhardt.hub.payments.PaymentGateway;
import dev.gustavogebhardt.hub.shared.ApiException;
import dev.gustavogebhardt.hub.shared.HubProperties;
import dev.gustavogebhardt.hub.shared.Ids;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

@Service
public class CommerceService implements CommerceApi {

    private final LeadRepository leads;
    private final OrderRepository orders;
    private final PaymentRepository payments;
    private final CatalogApi catalogApi;
    private final PaymentGateway paymentGateway;
    private final Outbox outbox;
    private final HubProperties properties;
    private final Clock clock;
    private final JsonMapper jsonMapper;
    private final SandboxWebhookClient webhookClient;
    private final TransactionTemplate transactions;

    public CommerceService(
            LeadRepository leads,
            OrderRepository orders,
            PaymentRepository payments,
            CatalogApi catalogApi,
            PaymentGateway paymentGateway,
            Outbox outbox,
            HubProperties properties,
            Clock clock,
            JsonMapper jsonMapper,
            SandboxWebhookClient webhookClient,
            TransactionTemplate transactions
    ) {
        this.leads = leads;
        this.orders = orders;
        this.payments = payments;
        this.catalogApi = catalogApi;
        this.paymentGateway = paymentGateway;
        this.outbox = outbox;
        this.properties = properties;
        this.clock = clock;
        this.jsonMapper = jsonMapper;
        this.webhookClient = webhookClient;
        this.transactions = transactions;
    }

    @Transactional
    public LeadSnapshot captureLead(String name, String email, String phone, boolean consent) {
        if (!consent) {
            throw ApiException.badRequest("CONSENT_REQUIRED", "É preciso autorizar o contato para entrar na lista.");
        }
        LeadEntity lead = new LeadEntity(Ids.uuid(), name.trim(), email.trim().toLowerCase(), blankToNull(phone), "sales-page", true, clock.instant());
        leads.save(lead);
        String payload = jsonMapper.writeValueAsString(new LeadPayload(lead.getId(), lead.getName(), lead.getEmail(), "SUCCESS"));
        outbox.enqueue("lead.captured:" + lead.getId(), "lead.captured", payload, lead.getId().toString());
        return toLead(lead);
    }

    /**
     * Not transactional on purpose: the provider call can take seconds and must not hold a database
     * connection. The order is stored first, so a charge always has an order to be matched against.
     */
    public CheckoutView checkout(CheckoutCommand command) {
        requireValidMethod(command);
        OfferView offer = catalogApi.activeOffer();
        OrderEntity order = orders.save(new OrderEntity(
                Ids.uuid(),
                Ids.publicCode(),
                offer.id(),
                command.name().trim(),
                command.email().trim().toLowerCase(),
                blankToNull(command.document()),
                offer.priceCents(),
                offer.currency(),
                command.method(),
                normalizeScenario(command.demoScenario()),
                clock.instant()
        ));

        PaymentGateway.ChargeResult charge;
        try {
            charge = charge(order, command);
        } catch (RuntimeException ex) {
            transactions.executeWithoutResult(status -> lockOrder(order.getId()).markFailed());
            throw ex;
        }
        CheckoutView view = transactions.execute(status -> recordCharge(order.getId(), charge));

        if (usesSandbox()) {
            switch (charge.status()) {
                case "PAID" -> webhookClient.dispatch(charge.providerRef(), "payment.paid", order.getPublicCode());
                case "FAILED" -> webhookClient.dispatch(charge.providerRef(), "payment.failed", order.getPublicCode());
                default -> {
                    // A Pix charge stays pending until the customer pays.
                }
            }
        }
        return view;
    }

    private static void requireValidMethod(CheckoutCommand command) {
        if ("CARD".equals(command.method())) {
            if (command.paymentToken() == null || command.paymentToken().isBlank()) {
                throw ApiException.badRequest("TOKEN_REQUIRED", "Envie o token do cartão. O número completo não é aceito no checkout.");
            }
        } else if (!"PIX".equals(command.method())) {
            throw ApiException.badRequest("INVALID_METHOD", "Escolha cartão ou Pix.");
        }
    }

    private PaymentGateway.ChargeResult charge(OrderEntity order, CheckoutCommand command) {
        if ("PIX".equals(command.method())) {
            return paymentGateway.createPix(order.getPublicCode(), order.getAmountCents(), order.getCurrency());
        }
        return paymentGateway.chargeCard(order.getPublicCode(), order.getAmountCents(), order.getCurrency(), command.paymentToken());
    }

    private CheckoutView recordCharge(UUID orderId, PaymentGateway.ChargeResult charge) {
        OrderEntity order = lockOrder(orderId);
        Instant now = clock.instant();
        PaymentEntity payment = payments.save(new PaymentEntity(
                Ids.uuid(),
                order.getId(),
                paymentGateway.providerName(),
                charge.providerRef(),
                order.getPaymentMethod(),
                charge.status(),
                order.getAmountCents(),
                charge.pixCopyPaste(),
                "PIX".equals(order.getPaymentMethod()) ? now.plusSeconds(1800) : null,
                charge.cardBrand(),
                charge.cardLast4(),
                now
        ));
        if ("FAILED".equals(charge.status())) {
            order.markFailed();
        }
        return view(order, payment);
    }

    @Transactional(readOnly = true)
    public CheckoutView checkoutStatus(String publicCode) {
        OrderEntity order = orders.findByPublicCode(publicCode)
                .orElseThrow(() -> ApiException.notFound("Pedido não encontrado."));
        PaymentEntity payment = payments.findFirstByOrderIdOrderByCreatedAtDesc(order.getId())
                .orElseThrow(() -> ApiException.notFound("Pagamento não encontrado."));
        return view(order, payment);
    }

    public CheckoutView confirmSandboxPix(String publicCode) {
        if (!properties.demoMode() || !usesSandbox()) {
            throw ApiException.forbidden("A confirmação simulada de Pix está desligada.");
        }
        OrderEntity order = orders.findByPublicCode(publicCode)
                .orElseThrow(() -> ApiException.notFound("Pedido não encontrado."));
        PaymentEntity payment = payments.findFirstByOrderIdOrderByCreatedAtDesc(order.getId())
                .orElseThrow(() -> ApiException.notFound("Pagamento não encontrado."));
        if (!"PIX".equals(payment.getMethod())) {
            throw ApiException.badRequest("NOT_PIX", "Este pedido não é Pix.");
        }
        if (!order.isPaid()) {
            webhookClient.dispatch(payment.getProviderRef(), "payment.paid", order.getPublicCode());
        }
        return view(order, payment);
    }

    private boolean usesSandbox() {
        return "sandbox".equals(paymentGateway.providerName());
    }

    private OrderEntity lockOrder(UUID orderId) {
        return orders.lockById(orderId).orElseThrow(() -> ApiException.notFound("Pedido não encontrado."));
    }

    @Override
    @Transactional
    public void applyPaymentEvent(String provider, String providerRef, String eventType) {
        PaymentEntity payment = payments.findByProviderAndProviderRef(provider, providerRef)
                .orElseThrow(() -> ApiException.notFound("Pagamento do webhook não encontrado."));
        OrderEntity order = lockOrder(payment.getOrderId());
        if (order.isPaid()) {
            // Paid is final. Providers do not guarantee order, so an older failure can arrive later.
            return;
        }
        Instant now = clock.instant();
        switch (eventType) {
            case "payment.paid" -> {
                payment.mark("PAID", now);
                order.markPaid(now);
                enqueuePurchase(order);
            }
            case "payment.failed" -> {
                payment.mark("FAILED", now);
                order.markFailed();
            }
            default -> throw new IllegalArgumentException("Unsupported payment event: " + eventType);
        }
    }

    private void enqueuePurchase(OrderEntity order) {
        String payload = jsonMapper.writeValueAsString(new PurchasePayload(
                order.getId(),
                order.getPublicCode(),
                order.getCustomerName(),
                order.getCustomerEmail(),
                order.getAmountCents(),
                order.getCurrency(),
                order.getPaymentMethod(),
                order.getDemoScenario()
        ));
        outbox.enqueue("payment.paid:" + order.getId(), "payment.paid", payload, order.getPublicCode());
    }

    @Override
    @Transactional(readOnly = true)
    public Page<LeadSnapshot> leads(Pageable pageable) {
        return leads.findAll(pageable).map(this::toLead);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<OrderSnapshot> orders(Pageable pageable) {
        return orders.findAll(pageable).map(this::toOrder);
    }

    @Override
    public long leadCount() {
        return leads.count();
    }

    @Override
    public long paidOrderCount() {
        return orders.countByStatus("PAID");
    }

    private CheckoutView view(OrderEntity order, PaymentEntity payment) {
        return new CheckoutView(
                order.getPublicCode(),
                order.getStatus(),
                order.getPaymentMethod(),
                order.getAmountCents(),
                order.getCurrency(),
                payment.getStatus(),
                payment.getPixCopyPaste(),
                payment.getPixExpiresAt(),
                payment.getCardBrand(),
                payment.getCardLast4(),
                properties.demoMode()
        );
    }

    private String normalizeScenario(String scenario) {
        if (!properties.demoMode() || scenario == null || scenario.isBlank()) {
            return "SUCCESS";
        }
        return switch (scenario) {
            case "TRANSIENT_FAILURE", "PERMANENT_FAILURE", "SUCCESS" -> scenario;
            default -> throw ApiException.badRequest("INVALID_SCENARIO", "Cenário de demonstração inválido.");
        };
    }

    private LeadSnapshot toLead(LeadEntity lead) {
        return new LeadSnapshot(lead.getId(), lead.getName(), lead.getEmail(), lead.getPhone(), lead.getSource(), lead.getCreatedAt());
    }

    private OrderSnapshot toOrder(OrderEntity order) {
        return new OrderSnapshot(
                order.getId(),
                order.getPublicCode(),
                order.getCustomerName(),
                order.getCustomerEmail(),
                order.getAmountCents(),
                order.getCurrency(),
                order.getStatus(),
                order.getPaymentMethod(),
                order.getDemoScenario(),
                order.getCreatedAt(),
                order.getPaidAt()
        );
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    public record CheckoutCommand(String name, String email, String document, String method, String paymentToken, String demoScenario) {
    }

    public record CheckoutView(
            String publicCode,
            String orderStatus,
            String method,
            int amountCents,
            String currency,
            String paymentStatus,
            String pixCopyPaste,
            Instant pixExpiresAt,
            String cardBrand,
            String cardLast4,
            boolean demoMode
    ) {
    }

    private record LeadPayload(UUID leadId, String name, String email, String demoScenario) {
    }

    private record PurchasePayload(
            UUID orderId,
            String publicCode,
            String name,
            String email,
            int amountCents,
            String currency,
            String method,
            String demoScenario
    ) {
    }
}
