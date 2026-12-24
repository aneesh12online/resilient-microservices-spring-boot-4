package dev.resilientshop.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.resilientshop.order.retry.BudgetedCaller;
import dev.resilientshop.order.retry.RetryBudget;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.core.retry.RetryException;
import org.springframework.web.client.ResourceAccessException;

class RetryBudgetTests {

    @Test
    void aDeadDependencyCannotMultiplyTraffic() {
        var caller = new BudgetedCaller(new RetryBudget(0.1, 10), 3, Duration.ofMillis(1));
        var attempts = new AtomicInteger();

        for (int i = 0; i < 100; i++) {
            assertThatThrownBy(() -> caller.call(() -> {
                attempts.incrementAndGet();
                throw new ResourceAccessException("down");
            })).isInstanceOf(RetryException.class);
        }

        // without a budget this would be 400 attempts
        assertThat(attempts.get()).isBetween(100, 130);
    }
}
