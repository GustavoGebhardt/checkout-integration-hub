package dev.gustavogebhardt.hub.ops.internal;

import dev.gustavogebhardt.hub.commerce.CommerceApi;
import dev.gustavogebhardt.hub.messaging.EventDirectory;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final EventDirectory events;
    private final CommerceApi commerceApi;

    public DashboardController(EventDirectory events, CommerceApi commerceApi) {
        this.events = events;
        this.commerceApi = commerceApi;
    }

    @GetMapping("/kpis")
    public DashboardKpis kpis() {
        EventDirectory.Kpis eventKpis = events.kpis();
        return new DashboardKpis(
                commerceApi.leadCount(),
                commerceApi.paidOrderCount(),
                eventKpis.total(),
                eventKpis.processed(),
                eventKpis.retrying(),
                eventKpis.dead(),
                eventKpis.queued()
        );
    }

    @GetMapping("/series")
    public List<EventDirectory.DayBucket> series() {
        return events.series();
    }

    @GetMapping("/events")
    public Page<EventDirectory.EventSummary> events(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String type,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        int safeSize = Math.min(Math.max(size, 1), 50);
        return events.search(status, type, PageRequest.of(Math.max(page, 0), safeSize, Sort.by(Sort.Direction.DESC, "createdAt")));
    }

    @GetMapping("/events/{id}")
    public EventDirectory.EventDetail detail(@PathVariable UUID id) {
        return events.detail(id);
    }

    @PostMapping("/events/{id}/retry")
    public EventDirectory.EventSummary retry(@PathVariable UUID id) {
        return events.retry(id);
    }

    @GetMapping("/leads")
    public Page<CommerceApi.LeadSnapshot> leads(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return commerceApi.leads(PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 50), Sort.by(Sort.Direction.DESC, "createdAt")));
    }

    @GetMapping("/orders")
    public Page<CommerceApi.OrderSnapshot> orders(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return commerceApi.orders(PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 50), Sort.by(Sort.Direction.DESC, "createdAt")));
    }

    public record DashboardKpis(
            long leads,
            long paidOrders,
            long events,
            long processed,
            long retrying,
            long dead,
            long queued
    ) {
    }
}
