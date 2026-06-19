package com.study.ecommerce.orders.application.query;

/** Linha do pedido no read model, já com subtotal calculado (desnormalizado). */
public record OrderLineView(String sku, int quantity, long unitPriceCents, long subtotalCents) {
}
