package dev.resilientshop.order;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/** One WireMock server standing in for every dependency. */
@SpringBootTest(properties = {"shop.payment.retry-delay=20ms",
        "resilience4j.retry.instances.inventory.wait-duration=10ms"})
public abstract class Stubs {

    protected static final WireMockServer SERVER =
            new WireMockServer(WireMockConfiguration.options().dynamicPort()
                    .containerThreads(100));

    static {
        SERVER.start();
    }

    @Autowired
    protected CircuitBreakerRegistry breakers;

    @DynamicPropertySource
    static void urls(DynamicPropertyRegistry registry) {
        for (String name : new String[] {"payment", "inventory", "catalog", "report", "shipping"}) {
            registry.add("shop." + name + ".url", SERVER::baseUrl);
        }
    }

    @BeforeEach
    void reset() {
        SERVER.resetAll();
        breakers.getAllCircuitBreakers().forEach(b -> b.reset());
    }
}
