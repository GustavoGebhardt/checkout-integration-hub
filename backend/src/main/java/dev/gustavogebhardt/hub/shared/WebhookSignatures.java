package dev.gustavogebhardt.hub.shared;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

public final class WebhookSignatures {

    private WebhookSignatures() {
    }

    public static String hmacSha256Hex(String secret, String payload) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException("Unable to sign payload", ex);
        }
    }

    public static boolean matches(String secret, String payload, String provided) {
        if (provided == null || provided.isBlank()) {
            return false;
        }
        String expected = "sha256=" + hmacSha256Hex(secret, payload);
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                provided.trim().getBytes(StandardCharsets.UTF_8)
        );
    }

    public static boolean stripeMatches(String secret, String payload, String header, Instant now, long toleranceSeconds) {
        if (header == null || header.isBlank()) {
            return false;
        }
        String timestamp = null;
        List<String> signatures = new ArrayList<>();
        for (String part : header.split(",")) {
            String[] kv = part.trim().split("=", 2);
            if (kv.length != 2) {
                continue;
            }
            if ("t".equals(kv[0])) {
                timestamp = kv[1];
            } else if ("v1".equals(kv[0])) {
                signatures.add(kv[1]);
            }
        }
        if (timestamp == null) {
            return false;
        }
        long ts;
        try {
            ts = Long.parseLong(timestamp);
        } catch (NumberFormatException ex) {
            return false;
        }
        if (Math.abs(now.getEpochSecond() - ts) > toleranceSeconds) {
            return false;
        }
        String expected = hmacSha256Hex(secret, timestamp + "." + payload);
        // Stripe sends one v1 per active secret while a secret is being rotated.
        return signatures.stream().anyMatch(signature -> MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                signature.getBytes(StandardCharsets.UTF_8)
        ));
    }
}
