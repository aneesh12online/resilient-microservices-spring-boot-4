package dev.resilientshop.inventory;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReservationService {

    private final JdbcClient jdbc;

    public ReservationService(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * One short transaction: claim the message, take the stock and write the
     * outgoing event. All three happen, or none.
     */
    @Transactional(timeout = 2)
    public boolean reserve(String messageId, String sku, int quantity) {
        int firstTime = jdbc.sql("""
                        insert into processed_message (id) values (?)
                        on conflict do nothing""")
                .param(messageId)
                .update();
        if (firstTime == 0) {
            return false; // delivered before: do nothing
        }
        int updated = jdbc.sql("""
                        update stock set available = available - :q
                        where sku = :sku and available >= :q""")
                .param("q", quantity)
                .param("sku", sku)
                .update();
        String type = updated == 1 ? "StockReserved" : "StockRejected";
        jdbc.sql("insert into outbox (type, payload) values (?, ?)")
                .param(type)
                .param(messageId + ":" + sku + ":" + quantity)
                .update();
        return updated == 1;
    }

    public int available(String sku) {
        return jdbc.sql("select available from stock where sku = ?")
                .param(sku)
                .query(Integer.class)
                .single();
    }
}
