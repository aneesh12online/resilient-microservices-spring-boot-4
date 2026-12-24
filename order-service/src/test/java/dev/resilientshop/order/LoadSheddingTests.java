package dev.resilientshop.order;

import static org.assertj.core.api.Assertions.assertThat;

import dev.resilientshop.order.shedding.LoadSheddingFilter;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class LoadSheddingTests {

    @Test
    void lowPriorityIsShedFirst() throws Exception {
        var filter = new LoadSheddingFilter(4);
        var release = new CountDownLatch(1);
        var entered = new CountDownLatch(2);
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < 2; i++) {
                executor.submit(() -> {
                    filter.doFilter(new MockHttpServletRequest(), new MockHttpServletResponse(),
                            (req, res) -> {
                                entered.countDown();
                                try {
                                    release.await();
                                } catch (InterruptedException e) {
                                    Thread.currentThread().interrupt();
                                }
                            });
                    return null;
                });
            }
            entered.await();

            var low = new MockHttpServletRequest();
            low.addHeader("X-Priority", "low");
            var lowResponse = new MockHttpServletResponse();
            filter.doFilter(low, lowResponse, (req, res) -> { });
            var normal = new MockHttpServletResponse();
            filter.doFilter(new MockHttpServletRequest(), normal, (req, res) -> { });

            assertThat(lowResponse.getStatus()).isEqualTo(503);
            assertThat(lowResponse.getHeader("Retry-After")).isEqualTo("2");
            assertThat(normal.getStatus()).isEqualTo(200);
            release.countDown();
        }
        assertThat(filter.inFlight()).isZero();
    }
}
