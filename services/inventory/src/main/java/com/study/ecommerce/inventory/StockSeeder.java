package com.study.ecommerce.inventory;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

/**
 * Semeia o estoque inicial no startup (idempotente: não sobrescreve se já existe).
 * SKUs alinhados com os exemplos do README.
 *
 * <p>Dica de estudo: {@code SKU-LIVRO} tem só 10 unidades — peça 11+ para FORÇAR um
 * {@code StockRejected} e ver a saga cancelar o pedido logo no primeiro passo.</p>
 */
@Component
public class StockSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(StockSeeder.class);

    private final InventoryService inventory;

    public StockSeeder(InventoryService inventory) {
        this.inventory = inventory;
    }

    @Override
    public void run(String... args) {
        inventory.seedIfAbsent("SKU-CAFE", 100);
        inventory.seedIfAbsent("SKU-CANECA", 50);
        inventory.seedIfAbsent("SKU-LIVRO", 10);
        log.info("Estoque inicial: CAFE={} CANECA={} LIVRO={}",
                inventory.available("SKU-CAFE"),
                inventory.available("SKU-CANECA"),
                inventory.available("SKU-LIVRO"));
    }
}
