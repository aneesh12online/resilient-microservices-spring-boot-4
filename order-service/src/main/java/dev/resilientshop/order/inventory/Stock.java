package dev.resilientshop.order.inventory;

public record Stock(String sku, int available, boolean stale) {
    static Stock unknown(String sku) {
        return new Stock(sku, 0, true);
    }
}
