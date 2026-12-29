package dev.gustavogebhardt.hub.payments.internal;

public final class CardRules {

    private CardRules() {
    }

    public static String digits(String number) {
        return number == null ? "" : number.replaceAll("\\D", "");
    }

    public static boolean luhn(String digits) {
        if (digits.length() < 13 || digits.length() > 19) {
            return false;
        }
        int sum = 0;
        boolean alternate = false;
        for (int i = digits.length() - 1; i >= 0; i--) {
            int n = digits.charAt(i) - '0';
            if (n < 0 || n > 9) {
                return false;
            }
            if (alternate) {
                n *= 2;
                if (n > 9) {
                    n -= 9;
                }
            }
            sum += n;
            alternate = !alternate;
        }
        return sum % 10 == 0;
    }

    public static String brand(String digits) {
        if (digits.startsWith("4")) {
            return "visa";
        }
        if (digits.startsWith("5")) {
            return "mastercard";
        }
        return "card";
    }
}
