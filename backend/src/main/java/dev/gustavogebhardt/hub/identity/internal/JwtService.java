package dev.gustavogebhardt.hub.identity.internal;

import dev.gustavogebhardt.hub.identity.AuthUser;
import dev.gustavogebhardt.hub.shared.HubProperties;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Service
public class JwtService {

    private static final Base64.Encoder B64 = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder B64D = Base64.getUrlDecoder();

    private final HubProperties properties;
    private final Clock clock;
    private final JsonMapper jsonMapper;

    public JwtService(HubProperties properties, Clock clock, JsonMapper jsonMapper) {
        this.properties = properties;
        this.clock = clock;
        this.jsonMapper = jsonMapper;
    }

    public String issue(AuthUser user) {
        Instant now = clock.instant();
        String header = B64.encodeToString("{\"alg\":\"HS256\",\"typ\":\"JWT\"}".getBytes(StandardCharsets.UTF_8));
        String payloadJson = """
                {"sub":"%s","email":"%s","name":"%s","role":"%s","iat":%d,"exp":%d}
                """.formatted(
                user.id(),
                escape(user.email()),
                escape(user.displayName()),
                escape(user.role()),
                now.getEpochSecond(),
                now.plusSeconds(60 * 60 * 12).getEpochSecond()
        ).trim();
        String payload = B64.encodeToString(payloadJson.getBytes(StandardCharsets.UTF_8));
        String signingInput = header + "." + payload;
        return signingInput + "." + sign(signingInput);
    }

    public AuthUser parse(String token) {
        String[] parts = token.split("\\.");
        if (parts.length != 3) {
            throw new IllegalArgumentException("invalid token");
        }
        String signingInput = parts[0] + "." + parts[1];
        if (!constantTimeEquals(sign(signingInput), parts[2])) {
            throw new IllegalArgumentException("invalid signature");
        }
        JsonNode node = jsonMapper.readTree(B64D.decode(parts[1]));
        long exp = node.get("exp").asLong();
        if (clock.instant().getEpochSecond() >= exp) {
            throw new IllegalArgumentException("expired");
        }
        return new AuthUser(
                UUID.fromString(node.get("sub").asString()),
                node.get("email").asString(),
                node.get("name").asString(),
                node.get("role").asString()
        );
    }

    private String sign(String input) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(properties.jwtSecret().getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return B64.encodeToString(mac.doFinal(input.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static boolean constantTimeEquals(String a, String b) {
        if (a.length() != b.length()) {
            return false;
        }
        int result = 0;
        for (int i = 0; i < a.length(); i++) {
            result |= a.charAt(i) ^ b.charAt(i);
        }
        return result == 0;
    }

    private static String escape(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
