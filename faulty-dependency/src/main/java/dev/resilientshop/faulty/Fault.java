package dev.resilientshop.faulty;

/** How the stub misbehaves right now. */
public record Fault(long latencyMillis, double errorRate, int status) {
    static final Fault NONE = new Fault(0, 0.0, 503);
}
