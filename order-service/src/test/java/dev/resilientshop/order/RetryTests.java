package dev.resilientshop.order;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static com.github.tomakehurst.wiremock.stubbing.Scenario.STARTED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.resilientshop.order.payment.PaymentClient;
import io.micrometer.core.instrument.MeterRegistry;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;

class RetryTests extends Stubs {

    private static final String PAID = "{\"paymentId\":\"p-1\",\"status\":\"PAID\"}";

    @Autowired
    PaymentClient payments;

    @Autowired
    MeterRegistry meters;

    @Test
    void retriesUntilTheServiceRecovers() {
        SERVER.stubFor(post("/api/payments").inScenario("flaky").whenScenarioStateIs(STARTED)
                .willReturn(serviceUnavailable()).willSetStateTo("second"));
        SERVER.stubFor(post("/api/payments").inScenario("flaky").whenScenarioStateIs("second")
                .willReturn(okJson(PAID)));

        assertThat(payments.charge("k-1", BigDecimal.TEN).status()).isEqualTo("PAID");

        // both attempts carried the same idempotency key
        SERVER.verify(2, postRequestedFor(urlEqualTo("/api/payments"))
                .withHeader("Idempotency-Key", equalTo("k-1")));
    }

    @Test
    void givesUpAfterThreeRetries() {
        SERVER.stubFor(post("/api/payments").willReturn(serviceUnavailable()));

        assertThatThrownBy(() -> payments.charge("k-2", BigDecimal.TEN))
                .isInstanceOf(HttpServerErrorException.class);
        SERVER.verify(4, postRequestedFor(urlEqualTo("/api/payments")));
        assertThat(meters.get("shop.retry.failures").counters()).isNotEmpty();
    }

    @Test
    void doesNotRetryAClientError() {
        SERVER.stubFor(post("/api/payments").willReturn(badRequest()));

        assertThatThrownBy(() -> payments.charge("k-3", BigDecimal.TEN))
                .isInstanceOf(HttpClientErrorException.class);
        SERVER.verify(1, postRequestedFor(urlEqualTo("/api/payments")));
    }

    @Test
    void stopsWhenTheTimeBudgetIsUsedUp() {
        // each attempt takes 700 ms, so the 2 s timeout ends the retries
        SERVER.stubFor(post("/api/payments")
                .willReturn(serviceUnavailable().withFixedDelay(700)));

        assertThatThrownBy(() -> payments.charge("k-4", BigDecimal.TEN))
                .isInstanceOf(HttpServerErrorException.class);
        assertThat(SERVER.getAllServeEvents().size()).isEqualTo(3);
    }
}
