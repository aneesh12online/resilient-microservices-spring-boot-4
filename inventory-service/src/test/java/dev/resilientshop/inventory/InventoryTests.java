package dev.resilientshop.inventory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.core.KafkaTemplate;

@SpringBootTest
@Import(Containers.class)
class InventoryTests {

    @Autowired
    ReservationService reservations;

    @Autowired
    OrderListener listener;

    @Autowired
    KafkaTemplate<String, String> kafka;

    @Autowired
    JdbcClient jdbc;

    private int count(String type) {
        return jdbc.sql("select count(*) from outbox where type = ? and sent")
                .param(type).query(Integer.class).single();
    }

    @Test
    void theSameMessageTwiceReservesOnce() {
        int before = reservations.available("A1");
        String id = UUID.randomUUID().toString();
        String message = "{\"orderId\":\"" + id + "\",\"sku\":\"A1\",\"quantity\":3}";

        kafka.send("orders", message);
        kafka.send("orders", message);

        await().atMost(Duration.ofSeconds(30))
                .untilAsserted(() -> assertThat(reservations.available("A1"))
                        .isEqualTo(before - 3));
        await().during(Duration.ofSeconds(2))
                .until(() -> reservations.available("A1") == before - 3);
    }

    @Test
    void aPoisonMessageGoesToTheDeadLetterTopic() {
        kafka.send("orders", "not json");

        await().atMost(Duration.ofSeconds(30))
                .untilAsserted(() -> assertThat(listener.deadLetters())
                        .containsKey("not json"));
    }

    @Test
    void theOutboxPublishesWhatTheTransactionWrote() {
        int before = count("StockRejected");

        reservations.reserve(UUID.randomUUID().toString(), "B2", 10_000);

        await().atMost(Duration.ofSeconds(30))
                .untilAsserted(() -> assertThat(count("StockRejected"))
                        .isEqualTo(before + 1));
    }

    @Test
    void theServerCancelsASlowStatement() {
        assertThatThrownBy(() -> jdbc.sql("select pg_sleep(5)").query().singleRow())
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("statement timeout");
    }
}
