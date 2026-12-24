package dev.resilientshop.order.deadline;

import java.time.Duration;
import java.util.Optional;

/** The moment by which the current request must be finished. */
public final class Deadline {

    public static final String HEADER = "X-Deadline-Ms";

    private static final ThreadLocal<Long> EXPIRES_AT = new ThreadLocal<>();

    private Deadline() {
    }

    public static void startWith(Duration budget) {
        EXPIRES_AT.set(System.nanoTime() + budget.toNanos());
    }

    public static Optional<Duration> remaining() {
        Long end = EXPIRES_AT.get();
        return end == null ? Optional.empty()
                : Optional.of(Duration.ofNanos(end - System.nanoTime()));
    }

    public static void clear() {
        EXPIRES_AT.remove();
    }
}
