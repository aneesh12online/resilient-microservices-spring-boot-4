package dev.resilientshop.order.catalog;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

@HttpExchange("/api/products")
public interface CatalogApi {

    @GetExchange("/{sku}")
    Product product(@PathVariable String sku);
}
