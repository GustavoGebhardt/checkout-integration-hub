package dev.gustavogebhardt.hub.commerce.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.gustavogebhardt.hub.TestProperties;
import dev.gustavogebhardt.hub.catalog.CatalogApi;
import dev.gustavogebhardt.hub.catalog.OfferView;
import dev.gustavogebhardt.hub.messaging.Outbox;
import dev.gustavogebhardt.hub.payments.PaymentGateway;
import dev.gustavogebhardt.hub.shared.ApiException;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

class CommerceServiceTest {

    private final OrderRepository orders = mock(OrderRepository.class);
    private final PaymentRepository payments = mock(PaymentRepository.class);
    private final CatalogApi catalog = mock(CatalogApi.class);
    private final PaymentGateway gateway = mock(PaymentGateway.class);
    private final Outbox outbox = mock(Outbox.class);
    private final SandboxWebhookClient webhooks = mock(SandboxWebhookClient.class);
    private final CommerceService service = new CommerceService(
            mock(LeadRepository.class), orders, payments, catalog, gateway, outbox, TestProperties.hub(true),
            Clock.systemUTC(), JsonMapper.builder().build(), webhooks, new TransactionTemplate(new NoOpTransactions()));

    private OrderEntity order;

    @BeforeEach
    void setUp() {
        when(gateway.providerName()).thenReturn("sandbox");
        when(catalog.activeOffer()).thenReturn(new OfferView(UUID.randomUUID(), "curso", "Curso", "", "", 49700, "BRL"));
        when(orders.save(any())).thenAnswer(call -> order = call.getArgument(0));
        when(orders.lockById(any())).thenAnswer(call -> Optional.of(order));
        when(payments.save(any())).thenAnswer(call -> call.getArgument(0));
    }

    @Test
    void callsTheProviderAndTheWebhookOutsideAnyTransaction() {
        when(gateway.chargeCard(any(), anyInt(), any(), any())).thenAnswer(call -> {
            assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isFalse();
            return new PaymentGateway.ChargeResult("sbx_1", "PAID", null, "visa", "4242");
        });
        doAnswer(call -> {
            assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isFalse();
            return null;
        }).when(webhooks).dispatch(any(), any(), any());

        service.checkout(card());

        verify(webhooks).dispatch(eq("sbx_1"), eq("payment.paid"), any());
    }

    @Test
    void marksTheOrderAsFailedWhenTheProviderRejectsTheCharge() {
        when(gateway.chargeCard(any(), anyInt(), any(), any())).thenThrow(ApiException.badRequest("PAYMENT_PROVIDER", "recusado"));

        assertThatThrownBy(() -> service.checkout(card())).isInstanceOf(ApiException.class);

        assertThat(order.getStatus()).isEqualTo("FAILED");
        verifyNoInteractions(webhooks);
    }

    @Test
    void aFailureThatArrivesAfterThePaymentIsIgnored() {
        PaymentEntity payment = pendingPayment();

        service.applyPaymentEvent("sandbox", "sbx_1", "payment.paid");
        service.applyPaymentEvent("sandbox", "sbx_1", "payment.failed");
        service.applyPaymentEvent("sandbox", "sbx_1", "payment.paid");

        assertThat(order.getStatus()).isEqualTo("PAID");
        assertThat(payment.getStatus()).isEqualTo("PAID");
        verify(outbox, times(1)).enqueue(any(), any(), any(), any());
    }

    @Test
    void aPaymentCanSucceedAfterAFailedTry() {
        pendingPayment();

        service.applyPaymentEvent("sandbox", "sbx_1", "payment.failed");
        service.applyPaymentEvent("sandbox", "sbx_1", "payment.paid");

        assertThat(order.getStatus()).isEqualTo("PAID");
    }

    private PaymentEntity pendingPayment() {
        Instant now = Instant.now();
        order = new OrderEntity(UUID.randomUUID(), "AURORA99", UUID.randomUUID(), "Nina", "nina@example.com", null,
                49700, "BRL", "CARD", "SUCCESS", now);
        PaymentEntity payment = new PaymentEntity(UUID.randomUUID(), order.getId(), "sandbox", "sbx_1", "CARD", "PENDING",
                49700, null, null, null, null, now);
        when(payments.findByProviderAndProviderRef("sandbox", "sbx_1")).thenReturn(Optional.of(payment));
        return payment;
    }

    private static CommerceService.CheckoutCommand card() {
        return new CommerceService.CheckoutCommand("Nina", "nina@example.com", null, "CARD", "sbx1.visa.4242.ok.abc12345", null);
    }

    private static final class NoOpTransactions extends AbstractPlatformTransactionManager {

        @Override
        protected Object doGetTransaction() {
            return new Object();
        }

        @Override
        protected void doBegin(Object transaction, TransactionDefinition definition) {
        }

        @Override
        protected void doCommit(DefaultTransactionStatus status) {
        }

        @Override
        protected void doRollback(DefaultTransactionStatus status) {
        }
    }
}
