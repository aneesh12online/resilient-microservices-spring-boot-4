package dev.resilientshop.inventory;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class StockController {

    public record Stock(String sku, int available, boolean stale) {
    }

    private final ReservationService reservations;

    public StockController(ReservationService reservations) {
        this.reservations = reservations;
    }

    @GetMapping("/api/stock/{sku}")
    Stock stock(@PathVariable String sku) {
        return new Stock(sku, reservations.available(sku), false);
    }
}
