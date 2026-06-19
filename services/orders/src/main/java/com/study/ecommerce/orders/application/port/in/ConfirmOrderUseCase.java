package com.study.ecommerce.orders.application.port.in;

/**
 * PORT DE ENTRADA: confirmar um pedido.
 *
 * <p>Acionado pela SAGA (via comando Kafka {@code ConfirmOrder}), não por um
 * humano no REST. Mostra que um caso de uso pode ter múltiplos adapters de
 * entrada (aqui, mensageria).</p>
 */
public interface ConfirmOrderUseCase {
    void confirm(String orderId);
}
