package dev.resilientshop.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class IdempotencyTests {

    private final IdempotencyStore store = new IdempotencyStore();
    private final AtomicInteger charges = new AtomicInteger();

    private PaymentResult charge() {
        charges.incrementAndGet();
        try {
            Thread.sleep(50);
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
        return new PaymentResult(UUID.randomUUID().toString(), "PAID");
    }

    @Test
    void twentySimultaneousCopiesChargeOnce() throws Exception {
        List<Future<PaymentResult>> results = new ArrayList<>();
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < 20; i++) {
                results.add(executor.submit(() -> store.once("k", "10", this::charge)));
            }
        }
        assertThat(charges.get()).isEqualTo(1);
        assertThat(results.stream().map(f -> f.resultNow().paymentId()).distinct())
                .hasSize(1);
    }

    @Test
    void aFailureIsNotRemembered() {
        assertThatThrownBy(() -> store.once("k", "10", () -> {
            throw new IllegalStateException("bank down");
        })).isInstanceOf(IllegalStateException.class);

        assertThat(store.once("k", "10", this::charge).status()).isEqualTo("PAID");
    }

    @Test
    void theSameKeyWithAnotherAmountIsRefused() {
        store.once("k", "10", this::charge);

        assertThatThrownBy(() -> store.once("k", "99", this::charge))
                .isInstanceOf(KeyReusedException.class);
    }
}
