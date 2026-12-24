package dev.resilientshop.payment;

public class KeyReusedException extends RuntimeException {
    public KeyReusedException(String key) {
        super("Idempotency key " + key + " was used for a different request");
    }
}
