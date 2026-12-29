package dev.gustavogebhardt.hub.fulfillment.internal;

import dev.gustavogebhardt.hub.fulfillment.EmailClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(prefix = "hub.integrations", name = "email-mode", havingValue = "simulated", matchIfMissing = true)
public class SimulatedEmailClient implements EmailClient {

    private static final Logger log = LoggerFactory.getLogger(SimulatedEmailClient.class);

    @Override
    public void send(String recipient, String subject, String body) {
        log.info("Simulated email to {} subject={}", recipient, subject);
    }
}
