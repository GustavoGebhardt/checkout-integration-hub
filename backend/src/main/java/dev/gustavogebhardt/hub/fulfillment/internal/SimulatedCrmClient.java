package dev.gustavogebhardt.hub.fulfillment.internal;

import dev.gustavogebhardt.hub.fulfillment.CrmClient;
import dev.gustavogebhardt.hub.shared.Ids;
import java.time.Clock;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@ConditionalOnProperty(prefix = "hub.integrations", name = "crm-mode", havingValue = "simulated", matchIfMissing = true)
public class SimulatedCrmClient implements CrmClient {

    private final CrmContactRepository contacts;
    private final Clock clock;

    public SimulatedCrmClient(CrmContactRepository contacts, Clock clock) {
        this.contacts = contacts;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void syncContact(String eventKey, String email, String name, String stage) {
        contacts.findByEmail(email.toLowerCase()).ifPresentOrElse(
                existing -> existing.update(name, stage, clock.instant()),
                () -> contacts.save(new CrmContactEntity(
                        Ids.uuid(),
                        email.toLowerCase(),
                        name,
                        stage,
                        "crm_" + Ids.publicCode(),
                        clock.instant()
                ))
        );
    }
}
