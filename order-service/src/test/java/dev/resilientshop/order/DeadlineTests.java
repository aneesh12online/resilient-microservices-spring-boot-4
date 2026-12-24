package dev.resilientshop.order;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.resilientshop.order.deadline.Deadline;
import dev.resilientshop.order.deadline.DeadlineExceededException;
import java.time.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.client.RestClient;

class DeadlineTests extends Stubs {

    @Autowired
    RestClient catalogRestClient;

    @AfterEach
    void clear() {
        Deadline.clear();
    }

    @Test
    void remainingBudgetTravelsWithTheCall() {
        SERVER.stubFor(get("/x").willReturn(ok("ok")));
        Deadline.startWith(Duration.ofSeconds(2));

        catalogRestClient.get().uri("/x").retrieve().body(String.class);

        String sent = SERVER.getAllServeEvents().getFirst().getRequest()
                .getHeader(Deadline.HEADER);
        assertThat(Long.parseLong(sent)).isBetween(1000L, 2000L);
    }

    @Test
    void noCallIsMadeWhenTheBudgetIsSpent() {
        Deadline.startWith(Duration.ofMillis(5));

        assertThatThrownBy(() -> catalogRestClient.get().uri("/x")
                .retrieve().body(String.class))
                .isInstanceOf(DeadlineExceededException.class);
        assertThat(SERVER.getAllServeEvents()).isEmpty();
    }
}
