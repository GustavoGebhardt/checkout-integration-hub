package dev.gustavogebhardt.hub.commerce;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface CommerceApi {

    void applyPaymentEvent(String provider, String providerRef, String status, String eventId);

    OrderSnapshot requireOrder(UUID orderId);

    OrderSnapshot requireOrderByCode(String publicCode);

    LeadSnapshot requireLead(UUID leadId);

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

    record NamedCount(String name, long count) {
    }

    List<OrderSnapshot> recentOrders();
}
