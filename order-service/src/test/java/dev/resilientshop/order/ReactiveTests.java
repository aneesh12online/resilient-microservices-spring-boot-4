package dev.resilientshop.order;

import static com.github.tomakehurst.wiremock.client.WireMock.*;

import dev.resilientshop.order.reactive.ReactiveStockClient;
import org.junit.jupiter.api.Test;
import reactor.core.Exceptions;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.test.StepVerifier;

class ReactiveTests extends Stubs {

    @Autowired
    ReactiveStockClient stock;

    @Test
    void retryableRetriesAReactivePipeline() {
        SERVER.stubFor(get("/api/stock/A1").willReturn(serverError()));

        StepVerifier.create(stock.retried("A1"))
                // Reactor wraps the last failure when retries run out
                .expectErrorMatches(error -> Exceptions.isRetryExhausted(error)
                        && error.getCause()
                                instanceof WebClientResponseException.InternalServerError)
                .verify();

        SERVER.verify(3, getRequestedFor(urlEqualTo("/api/stock/A1")));
    }

    @Test
    void theTimeLimiterEndsASlowCallAndTheDefaultIsReturned() {
        SERVER.stubFor(get("/api/stock/A1").willReturn(ok("x").withFixedDelay(2000)));

        StepVerifier.create(stock.guarded("A1"))
                .expectNext("{\"available\":null}")
                .verifyComplete();
    }
}
