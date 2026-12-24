package dev.resilientshop.inventory;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.BackOff;
import org.springframework.kafka.annotation.DltHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.annotation.RetryableTopic;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
public class OrderListener {

    public record OrderPlaced(String orderId, String sku, int quantity) {
    }

    private static final Logger log = LoggerFactory.getLogger(OrderListener.class);

    private final ReservationService reservations;
    private final JsonMapper json;
    private final Map<String, String> deadLetters = new ConcurrentHashMap<>();

    public OrderListener(ReservationService reservations, JsonMapper json) {
        this.reservations = reservations;
        this.json = json;
    }

    /**
     * A failure sends the record to a retry topic, so it does not block the
     * records behind it. After the last attempt it goes to the dead letter
     * topic. A message that cannot be parsed skips the retries.
     */
    @RetryableTopic(
            attempts = "4",
            backOff = @BackOff(delay = 200, multiplier = 2.0),
            exclude = tools.jackson.core.JacksonException.class,
            autoCreateTopics = "true")
    @KafkaListener(topics = "orders", groupId = "inventory")
    void onOrder(String payload) {
        OrderPlaced order = json.readValue(payload, OrderPlaced.class);
        reservations.reserve(order.orderId(), order.sku(), order.quantity());
    }

    @DltHandler
    void dead(String payload, @Header(KafkaHeaders.RECEIVED_TOPIC) String topic) {
        log.error("Giving up on {} from {}", payload, topic);
        deadLetters.put(payload, topic);
    }

    Map<String, String> deadLetters() {
        return deadLetters;
    }
}
