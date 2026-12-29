package dev.gustavogebhardt.hub.ingestion.internal;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/webhooks")
public class WebhookController {

    private final WebhookService webhookService;

    public WebhookController(WebhookService webhookService) {
        this.webhookService = webhookService;
    }

    @PostMapping("/sandbox")
    public ResponseEntity<WebhookService.WebhookAck> sandbox(
            @RequestBody String rawBody,
            @RequestHeader(value = "X-Hub-Signature", required = false) String signature,
            @RequestHeader(value = "X-Hub-Event-Id", required = false) String eventId
    ) {
        return ResponseEntity.ok(webhookService.acceptSandbox(rawBody, signature, eventId));
    }

    @PostMapping("/stripe")
    public ResponseEntity<WebhookService.WebhookAck> stripe(
            @RequestBody String rawBody,
            @RequestHeader(value = "Stripe-Signature", required = false) String signature
    ) {
        return ResponseEntity.ok(webhookService.acceptStripe(rawBody, signature));
    }
}
