package dev.resilientshop.order.retry;

import java.util.concurrent.atomic.AtomicLong;

/**
 * Lets retries be only a fraction of normal calls. Every first attempt adds
 * a little credit; every retry spends one unit. When a dependency is down,
 * the credit runs out and retrying stops.
 */
public class RetryBudget {

    private static final long UNIT = 1000;

    private final long earnedPerCall;
    private final long ceiling;
    private final AtomicLong credit;

    public RetryBudget(double ratio, int burst) {
        this.earnedPerCall = Math.round(ratio * UNIT);
        this.ceiling = burst * UNIT;
        this.credit = new AtomicLong(ceiling);
    }

    public void recordCall() {
        credit.updateAndGet(value -> Math.min(ceiling, value + earnedPerCall));
    }

    public boolean tryRetry() {
        long before = credit.getAndUpdate(v -> v >= UNIT ? v - UNIT : v);
        return before >= UNIT;
    }
}
