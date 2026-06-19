package com.study.ecommerce.orders.application.port.in;

import com.study.ecommerce.buildingblocks.cqrs.Command;

import java.util.List;

/**
 * COMMAND para criar um pedido (lado de ESCRITA do CQRS).
 *
 * <p>É um DTO de entrada: dados crus vindos do adapter REST, ainda não validados
 * pelas regras de domínio. A validação de negócio acontece dentro do agregado
 * {@code Order.place(...)}, não aqui.</p>
 */
public record PlaceOrderCommand(String customerId, List<Item> items) implements Command {

    public record Item(String sku, int quantity, long unitPriceCents) {
    }
}
