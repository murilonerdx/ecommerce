package com.study.ecommerce.inventory;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoint para inspecionar o estoque durante os experimentos.
 * <pre>curl http://localhost:8084/stock/SKU-CAFE</pre>
 */
@RestController
@RequestMapping("/stock")
public class StockController {

    private final InventoryService inventory;

    public StockController(InventoryService inventory) {
        this.inventory = inventory;
    }

    @GetMapping("/{sku}")
    public StockLevel get(@PathVariable String sku) {
        return new StockLevel(sku, inventory.available(sku));
    }

    public record StockLevel(String sku, long available) {
    }
}
