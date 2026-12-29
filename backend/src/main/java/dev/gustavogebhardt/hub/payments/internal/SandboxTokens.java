package dev.gustavogebhardt.hub.payments.internal;

import dev.gustavogebhardt.hub.shared.ApiException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class SandboxTokens {

    private static final Pattern TOKEN = Pattern.compile("^sbx1\\.(visa|mastercard|card)\\.(\\d{4})\\.(ok|no)\\.[a-zA-Z0-9]{8,32}$");

    private SandboxTokens() {
    }

    public static Parsed parse(String token) {
        if (token == null) {
            throw ApiException.badRequest("INVALID_TOKEN", "Token de pagamento inválido.");
        }
        Matcher matcher = TOKEN.matcher(token);
        if (!matcher.matches()) {
            throw ApiException.badRequest("INVALID_TOKEN", "Token de pagamento inválido.");
        }
        String last4 = matcher.group(2);
        boolean decline = "no".equals(matcher.group(3)) || "0002".equals(last4);
        return new Parsed(matcher.group(1), last4, decline);
    }

    public record Parsed(String brand, String last4, boolean decline) {
    }
}
