package dev.resilientshop.order.payment;

import java.math.BigDecimal;
import java.util.Map;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

@Component
public class PaymentClient {

    private final RestClient client;

    public PaymentClient(RestClient paymentRestClient) {
        this.client = paymentRestClient;
    }

    /**
     * Safe to retry only because the payment service remembers the
     * idempotency key. The key comes from the caller, so every attempt
     * sends the same one.
     */
    @Retryable(
            includes = {ResourceAccessException.class, HttpServerErrorException.class},
            maxRetries = 3,
            delayString = "${shop.payment.retry-delay:100ms}",
            multiplier = 2,
            jitter = 50,
            maxDelay = 1000,
            timeout = 2000)
    public PaymentResult charge(String idempotencyKey, BigDecimal amount) {
        return client.post()
                .uri("/api/payments")
                .header("Idempotency-Key", idempotencyKey)
                .body(Map.of("amount", amount))
                .retrieve()
                .body(PaymentResult.class);
    }
}
