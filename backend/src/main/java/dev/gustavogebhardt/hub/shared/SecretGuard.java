package dev.gustavogebhardt.hub.shared;

import java.util.Arrays;
import java.util.Set;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

@Component
public class SecretGuard {

    static final String DEMO_JWT = "local-demo-only-jwt-secret-32bytes";
    static final String DEMO_WEBHOOK = "local-demo-only-webhook-secret";
    private static final Set<String> PLACEHOLDERS = Set.of(DEMO_JWT, DEMO_WEBHOOK);

    public SecretGuard(HubProperties properties, Environment environment) {
        boolean demo = Arrays.asList(environment.getActiveProfiles()).contains("demo");
        requireSecret("JWT_SECRET", properties.jwtSecret(), demo, 32);
        requireSecret("WEBHOOK_SECRET", properties.webhookSecret(), demo, 16);
    }

    static void requireSecret(String name, String value, boolean demoProfile, int minLength) {
        if (value == null || value.isBlank()) {
            throw new IllegalStateException(name + " must be set.");
        }
        if (!demoProfile && PLACEHOLDERS.contains(value)) {
            throw new IllegalStateException(name + " still uses the demo placeholder. Set a real secret or activate the demo profile.");
        }
        if (!demoProfile && value.length() < minLength) {
            throw new IllegalStateException(name + " is shorter than " + minLength + " characters.");
        }
    }
}
