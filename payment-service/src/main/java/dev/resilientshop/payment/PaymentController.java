package dev.resilientshop.payment;

import java.math.BigDecimal;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/payments")
public class PaymentController {

    public record Charge(BigDecimal amount) {
    }

    private final IdempotencyStore store;
    private final AtomicInteger charged = new AtomicInteger();

    public PaymentController(IdempotencyStore store) {
        this.store = store;
    }

    @PostMapping
    PaymentResult charge(@RequestHeader("Idempotency-Key") String key,
            @RequestBody Charge charge) {
        return store.once(key, charge.amount().toPlainString(), () -> {
            charged.incrementAndGet();
            return new PaymentResult(UUID.randomUUID().toString(), "PAID");
        });
    }

    int timesCharged() {
        return charged.get();
    }

    @ExceptionHandler(KeyReusedException.class)
    @ResponseStatus(HttpStatus.UNPROCESSABLE_CONTENT)
    ProblemDetail reused(KeyReusedException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_CONTENT, e.getMessage());
    }
}
