package com.study.ecommerce.orders.infrastructure.web;

/** Resposta da criação de pedido: devolve o id gerado para o cliente consultar. */
public record PlaceOrderResponse(String orderId) {
}
