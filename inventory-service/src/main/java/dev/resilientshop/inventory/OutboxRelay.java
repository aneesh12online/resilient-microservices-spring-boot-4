package dev.resilientshop.inventory;

import java.util.List;
import java.util.concurrent.TimeUnit;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Publishes what the business transaction wrote to the outbox table. */
@Component
public class OutboxRelay {

    private record Event(long id, String type, String payload) {
    }

    private final JdbcClient jdbc;
    private final KafkaTemplate<String, String> kafka;

    public OutboxRelay(JdbcClient jdbc, KafkaTemplate<String, String> kafka) {
        this.jdbc = jdbc;
        this.kafka = kafka;
    }

    @Scheduled(fixedDelayString = "${shop.outbox.delay:500ms}")
    @Transactional
    void publish() throws Exception {
        List<Event> events = jdbc.sql("""
                        select id, type, payload from outbox
                        where sent = false order by id limit 50
                        for update skip locked""")
                .query(Event.class)
                .list();
        for (Event event : events) {
            // wait for the broker to confirm before marking it sent
            kafka.send("stock-events", event.type(), event.payload())
                    .get(5, TimeUnit.SECONDS);
            jdbc.sql("update outbox set sent = true where id = ?")
                    .param(event.id())
                    .update();
        }
    }
}
