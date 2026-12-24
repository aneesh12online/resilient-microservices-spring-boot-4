package dev.resilientshop.catalog;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final ProductService service;

    public ProductController(ProductService service) {
        this.service = service;
    }

    @GetMapping("/{sku}")
    ResponseEntity<Product> product(@PathVariable String sku) {
        Product found = service.find(sku);
        return found == null ? ResponseEntity.notFound().build() : ResponseEntity.ok(found);
    }
}
