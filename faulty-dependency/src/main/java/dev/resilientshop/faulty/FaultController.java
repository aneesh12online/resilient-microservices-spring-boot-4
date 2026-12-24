package dev.resilientshop.faulty;

import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
public class FaultController {

    private final AtomicReference<Fault> fault = new AtomicReference<>(Fault.NONE);
    private final AtomicInteger calls = new AtomicInteger();

    @PutMapping("/fault")
    Fault set(@RequestBody Fault next) {
        fault.set(next);
        calls.set(0);
        return next;
    }

    @GetMapping("/calls")
    int calls() {
        return calls.get();
    }

    @RequestMapping("/api/**")
    ResponseEntity<Map<String, Object>> work() throws InterruptedException {
        calls.incrementAndGet();
        Fault now = fault.get();
        Thread.sleep(now.latencyMillis());
        if (ThreadLocalRandom.current().nextDouble() < now.errorRate()) {
            return ResponseEntity.status(now.status()).body(Map.of("error", "injected"));
        }
        // enough fields to stand in for the stock service in the labs
        return ResponseEntity.ok(Map.of("status", "OK", "sku", "A1", "available", 100,
                "stale", false));
    }
}
