package dev.resilientshop.order.payment;

import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.resilience.retry.MethodRetryEvent;
import org.springframework.stereotype.Component;

/** Counts and logs every failed attempt of a @Retryable method. */
@Component
public class RetryEventLog {

    private static final Logger log = LoggerFactory.getLogger(RetryEventLog.class);

    private final MeterRegistry meters;

    public RetryEventLog(MeterRegistry meters) {
        this.meters = meters;
    }

    @EventListener
    void on(MethodRetryEvent event) {
        String method = event.getMethod().getName();
        meters.counter("shop.retry.failures", "method", method,
                "aborted", Boolean.toString(event.isRetryAborted())).increment();
        log.warn("Attempt of {} failed: {}", method, event.getFailure().toString());
    }
}
