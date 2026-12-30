package dev.gustavogebhardt.hub.commerce;

import java.time.Instant;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface CommerceApi {

    /** Applies {@code payment.paid} or {@code payment.failed}. Safe to call again for the same payment. */
    void applyPaymentEvent(String provider, String providerRef, String eventType);

    Page<LeadSnapshot> leads(Pageable pageable);

    Page<OrderSnapshot> orders(Pageable pageable);

    long leadCount();

    long paidOrderCount();

    record LeadSnapshot(UUID id, String name, String email, String phone, String source, Instant createdAt) {
    }

    record OrderSnapshot(
            UUID id,
            String publicCode,
            String customerName,
            String customerEmail,
            int amountCents,
            String currency,
            String status,
            String paymentMethod,
            String demoScenario,
            Instant createdAt,
            Instant paidAt
    ) {
    }
}
