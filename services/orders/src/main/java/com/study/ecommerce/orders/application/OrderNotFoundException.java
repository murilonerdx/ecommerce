package com.study.ecommerce.orders.application;

/** Lançada quando um pedido referenciado não existe (mapeada para HTTP 404). */
public class OrderNotFoundException extends RuntimeException {

    public OrderNotFoundException(String orderId) {
        super("Pedido não encontrado: " + orderId);
    }
}
