package com.study.ecommerce.orders.application.port.in;

/**
 * PORT DE ENTRADA: cancelar um pedido (acionado pela compensação da saga).
 */
public interface CancelOrderUseCase {
    void cancel(String orderId, String reason);
}
