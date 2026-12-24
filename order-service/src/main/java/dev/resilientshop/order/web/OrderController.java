package dev.resilientshop.order.web;

import dev.resilientshop.order.catalog.PriceService;
import dev.resilientshop.order.catalog.Product;
import dev.resilientshop.order.inventory.InventoryClient;
import dev.resilientshop.order.inventory.Stock;
import dev.resilientshop.order.payment.PaymentClient;
import dev.resilientshop.order.payment.PaymentResult;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import java.math.BigDecimal;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/orders")
public class OrderController {

    public record NewOrder(String sku, int quantity) {
    }

    public record Order(String status, String paymentId, BigDecimal total) {
    }

    private final PriceService prices;
    private final InventoryClient inventory;
    private final PaymentClient payments;

    public OrderController(PriceService prices, InventoryClient inventory,
            PaymentClient payments) {
        this.prices = prices;
        this.inventory = inventory;
        this.payments = payments;
    }

    @PostMapping
    @RateLimiter(name = "orders")
    public ResponseEntity<Order> place(@RequestBody NewOrder order,
            @RequestHeader("Idempotency-Key") String key) {
        Product product = prices.price(order.sku());
        Stock stock = inventory.stock(order.sku());
        if (!stock.stale() && stock.available() < order.quantity()) {
            return ResponseEntity.status(409).body(new Order("OUT_OF_STOCK", null, null));
        }
        BigDecimal total = product.price().multiply(BigDecimal.valueOf(order.quantity()));
        PaymentResult payment = payments.charge(key, total);
        // stale stock: take the order, confirm the stock later
        String status = stock.stale() ? "ACCEPTED_PENDING_STOCK" : "CONFIRMED";
        return ResponseEntity.ok(new Order(status, payment.paymentId(), total));
    }
}
