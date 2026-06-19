package com.study.ecommerce.orders.application.port.in;

import com.study.ecommerce.orders.domain.model.OrderId;

/**
 * PORT DE ENTRADA (driving port): o caso de uso "criar pedido".
 *
 * <p>Na Arq. Hexagonal, o adapter REST depende desta interface, não da
 * implementação. Isso permite trocar o adapter (REST → gRPC → CLI) ou testar o
 * caso de uso sem subir o Spring MVC.</p>
 */
public interface PlaceOrderUseCase {

    /** Cria o pedido e retorna sua nova identidade. */
    OrderId placeOrder(PlaceOrderCommand command);
}
