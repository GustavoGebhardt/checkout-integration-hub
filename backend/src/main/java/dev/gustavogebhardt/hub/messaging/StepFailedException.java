package dev.gustavogebhardt.hub.messaging;

/** Thrown by an {@link IntegrationHandler} to say which of its steps failed, so an operator sees where the event stopped. */
public class StepFailedException extends RuntimeException {

    private final String step;

    public StepFailedException(String step, RuntimeException cause) {
        super(cause.getMessage() == null ? cause.getClass().getSimpleName() : cause.getMessage(), cause);
        this.step = step;
    }

    public String step() {
        return step;
    }
}
