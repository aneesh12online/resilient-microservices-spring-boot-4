package dev.resilientshop.order.retry;

import java.time.Duration;
import java.util.function.Supplier;
import org.springframework.core.retry.RetryException;
import org.springframework.core.retry.RetryPolicy;
import org.springframework.core.retry.RetryTemplate;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;

/** RetryTemplate with a shared retry budget. */
public class BudgetedCaller {

    private final RetryBudget budget;
    private final RetryTemplate template;

    public BudgetedCaller(RetryBudget budget, int maxRetries, Duration delay) {
        this.budget = budget;
        RetryPolicy policy = RetryPolicy.builder()
                .maxRetries(maxRetries)
                .delay(delay)
                .includes(ResourceAccessException.class, HttpServerErrorException.class)
                // the predicate is asked before each retry
                .predicate(failure -> budget.tryRetry())
                .build();
        this.template = new RetryTemplate(policy);
    }

    public <T> T call(Supplier<T> action) throws RetryException {
        budget.recordCall();
        return template.execute(action::get);
    }
}
