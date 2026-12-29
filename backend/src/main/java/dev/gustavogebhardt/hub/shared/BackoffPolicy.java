package dev.gustavogebhardt.hub.shared;

public final class BackoffPolicy {

    private BackoffPolicy() {
    }

    public static int delaySeconds(int attemptNumber, int baseDelaySeconds, int maxDelaySeconds) {
        int exponent = Math.max(0, attemptNumber - 1);
        long delay = (long) baseDelaySeconds << Math.min(exponent, 10);
        return (int) Math.min(delay, maxDelaySeconds);
    }
}
