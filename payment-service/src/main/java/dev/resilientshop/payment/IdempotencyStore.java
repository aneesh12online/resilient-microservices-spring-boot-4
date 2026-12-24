package dev.resilientshop.payment;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import org.springframework.stereotype.Component;

/**
 * Runs the work for a key once, even when two copies of a request arrive
 * together. In memory for the book; use a database table with a unique
 * key in production.
 */
@Component
public class IdempotencyStore {

    private record Entry(String fingerprint, CompletableFuture<PaymentResult> result) {
    }

    private final ConcurrentHashMap<String, Entry> entries = new ConcurrentHashMap<>();

    public PaymentResult once(String key, String fingerprint, Supplier<PaymentResult> work) {
        Entry mine = new Entry(fingerprint, new CompletableFuture<>());
        Entry first = entries.putIfAbsent(key, mine);
        if (first != null) {
            if (!first.fingerprint().equals(fingerprint)) {
                throw new KeyReusedException(key);
            }
            try {
                return first.result().join();
            } catch (CompletionException e) {
                throw (RuntimeException) e.getCause();
            }
        }
        try {
            PaymentResult result = work.get();
            mine.result().complete(result);
            return result;
        } catch (RuntimeException e) {
            // a failed attempt must not be remembered
            entries.remove(key, mine);
            mine.result().completeExceptionally(e);
            throw e;
        }
    }
}
