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
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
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
            SandboxWebhookClient webhookClient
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

    @Transactional
    public CheckoutView checkout(CheckoutCommand command) {
        OfferView offer = catalogApi.activeOffer();
        String scenario = normalizeScenario(command.demoScenario());
        OrderEntity order = new OrderEntity(
                Ids.uuid(),
                Ids.publicCode(),
                offer.id(),
                command.name().trim(),
                command.email().trim().toLowerCase(),
                blankToNull(command.document()),
                offer.priceCents(),
                offer.currency(),
                command.method(),
                scenario,
                clock.instant()
        );
        orders.save(order);

        PaymentGateway.ChargeResult charge;
        if ("PIX".equals(command.method())) {
            charge = paymentGateway.createPix(order.getPublicCode(), order.getAmountCents(), order.getCurrency());
        } else if ("CARD".equals(command.method())) {
            if (command.paymentToken() == null || command.paymentToken().isBlank()) {
                throw ApiException.badRequest("TOKEN_REQUIRED", "Envie o token do cartão. O número completo não é aceito no checkout.");
            }
            charge = paymentGateway.chargeCard(order.getPublicCode(), order.getAmountCents(), order.getCurrency(), command.paymentToken());
        } else {
            throw ApiException.badRequest("INVALID_METHOD", "Escolha cartão ou Pix.");
        }

        PaymentEntity payment = new PaymentEntity(
                Ids.uuid(),
                order.getId(),
                paymentGateway.providerName(),
                charge.providerRef(),
                command.method(),
                charge.status(),
                order.getAmountCents(),
                charge.pixCopyPaste(),
                "PIX".equals(command.method()) ? clock.instant().plusSeconds(1800) : null,
                charge.cardBrand(),
                charge.cardLast4(),
                clock.instant()
        );
        payments.save(payment);

        if ("sandbox".equals(paymentGateway.providerName()) && "PAID".equals(charge.status())) {
            dispatchAfterCommit(payment.getProviderRef(), "payment.paid", order.getPublicCode());
        } else if ("FAILED".equals(charge.status())) {
            order.markFailed();
            dispatchAfterCommit(payment.getProviderRef(), "payment.failed", order.getPublicCode());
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

    @Transactional
    public CheckoutView confirmSandboxPix(String publicCode) {
        if (!properties.demoMode() || properties.stripe().enabled()) {
            throw ApiException.forbidden("A confirmação simulada de Pix está desligada.");
        }
        OrderEntity order = orders.findByPublicCode(publicCode)
                .orElseThrow(() -> ApiException.notFound("Pedido não encontrado."));
        PaymentEntity payment = payments.findFirstByOrderIdOrderByCreatedAtDesc(order.getId())
                .orElseThrow(() -> ApiException.notFound("Pagamento não encontrado."));
        if (!"PIX".equals(payment.getMethod())) {
            throw ApiException.badRequest("NOT_PIX", "Este pedido não é Pix.");
        }
        if ("PAID".equals(order.getStatus())) {
            return view(order, payment);
        }
        dispatchAfterCommit(payment.getProviderRef(), "payment.paid", order.getPublicCode());
        return view(order, payment);
    }

    private void dispatchAfterCommit(String providerRef, String type, String orderCode) {
        if (org.springframework.transaction.support.TransactionSynchronizationManager.isSynchronizationActive()) {
            org.springframework.transaction.support.TransactionSynchronizationManager.registerSynchronization(
                    new org.springframework.transaction.support.TransactionSynchronization() {
                        @Override
                        public void afterCommit() {
                            webhookClient.dispatch(providerRef, type, orderCode);
                        }
                    }
            );
        } else {
            webhookClient.dispatch(providerRef, type, orderCode);
        }
    }

    @Override
    @Transactional
    public void applyPaymentEvent(String provider, String providerRef, String status, String eventId) {
        PaymentEntity payment = payments.findByProviderRef(providerRef)
                .orElseThrow(() -> ApiException.notFound("Pagamento do webhook não encontrado."));
        OrderEntity order = orders.findById(payment.getOrderId())
                .orElseThrow(() -> ApiException.notFound("Pedido do webhook não encontrado."));
        if ("PAID".equals(order.getStatus()) && "payment.paid".equals(status)) {
            return;
        }
        if ("payment.paid".equals(status) || "PAID".equals(status)) {
            payment.mark("PAID", clock.instant());
            order.markPaid(clock.instant());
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
        } else if ("payment.failed".equals(status) || "FAILED".equals(status)) {
            payment.mark("FAILED", clock.instant());
            order.markFailed();
        }
    }

    @Override
    @Transactional(readOnly = true)
    public OrderSnapshot requireOrder(UUID orderId) {
        return toOrder(orders.findById(orderId).orElseThrow(() -> ApiException.notFound("Pedido não encontrado.")));
    }

    @Override
    @Transactional(readOnly = true)
    public OrderSnapshot requireOrderByCode(String publicCode) {
        return toOrder(orders.findByPublicCode(publicCode).orElseThrow(() -> ApiException.notFound("Pedido não encontrado.")));
    }

    @Override
    @Transactional(readOnly = true)
    public LeadSnapshot requireLead(UUID leadId) {
        return toLead(leads.findById(leadId).orElseThrow(() -> ApiException.notFound("Lead não encontrado.")));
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

    @Override
    @Transactional(readOnly = true)
    public List<OrderSnapshot> recentOrders() {
        return orders.findTop8ByOrderByCreatedAtDesc().stream().map(this::toOrder).toList();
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
            java.time.Instant pixExpiresAt,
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
