package dev.gustavogebhardt.hub.shared;

import java.security.SecureRandom;
import java.util.UUID;

public final class Ids {

    private static final char[] ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789".toCharArray();
    private static final SecureRandom RANDOM = new SecureRandom();

    private Ids() {
    }

    public static UUID uuid() {
        return UUID.randomUUID();
    }

    public static String publicCode() {
        char[] chars = new char[8];
        for (int i = 0; i < chars.length; i++) {
            chars[i] = ALPHABET[RANDOM.nextInt(ALPHABET.length)];
        }
        return new String(chars);
    }

    public static String token() {
        return "tok_" + UUID.randomUUID().toString().replace("-", "");
    }
}
