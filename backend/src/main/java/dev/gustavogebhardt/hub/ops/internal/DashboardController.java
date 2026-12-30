package dev.gustavogebhardt.hub.ops.internal;

import dev.gustavogebhardt.hub.commerce.CommerceApi;
import dev.gustavogebhardt.hub.messaging.EventDirectory;
import java.time.Clock;
import java.time.Duration;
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

    private static final int MAX_TIMELINE_HOURS = 24 * 14;

    private final EventDirectory events;
    private final CommerceApi commerceApi;
    private final Clock clock;

    public DashboardController(EventDirectory events, CommerceApi commerceApi, Clock clock) {
        this.events = events;
        this.commerceApi = commerceApi;
        this.clock = clock;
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
                eventKpis.queued() + eventKpis.processing()
        );
    }

    @GetMapping("/timeline")
    public EventDirectory.Timeline timeline(@RequestParam(defaultValue = "24") int hours) {
        return events.timeline(clock.instant().minus(Duration.ofHours(Math.clamp(hours, 1, MAX_TIMELINE_HOURS))));
    }

    @GetMapping("/events")
    public Page<EventDirectory.EventSummary> events(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String type,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return events.search(status, type, newestFirst(page, size));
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
        return commerceApi.leads(newestFirst(page, size));
    }

    @GetMapping("/orders")
    public Page<CommerceApi.OrderSnapshot> orders(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return commerceApi.orders(newestFirst(page, size));
    }

    private static PageRequest newestFirst(int page, int size) {
        return PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, 50), Sort.by(Sort.Direction.DESC, "createdAt"));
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
