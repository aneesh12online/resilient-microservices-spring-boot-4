package dev.resilientshop.catalog;

import java.math.BigDecimal;
import java.util.Map;
import org.springframework.stereotype.Service;

@Service
public class ProductService {

    private final Map<String, Product> products = Map.of(
            "A1", new Product("A1", "Pen", new BigDecimal("2.50")),
            "B2", new Product("B2", "Notebook", new BigDecimal("4.00")));

    public Product find(String sku) {
        return products.get(sku);
    }
}
