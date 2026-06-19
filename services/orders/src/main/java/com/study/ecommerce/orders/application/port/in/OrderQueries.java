package com.study.ecommerce.orders.application.port.in;

import com.study.ecommerce.orders.application.query.OrderEventView;
import com.study.ecommerce.orders.application.query.OrderView;

import java.util.List;
import java.util.Optional;

/**
 * PORT DE ENTRADA do lado de LEITURA (CQRS).
 *
 * <p>Deliberadamente separado dos use cases de escrita: leitura e escrita têm
 * modelos, otimizações e até bancos diferentes. {@link #findById} lê do read model
 * (Redis); {@link #history} lê do event store (auditoria/replay).</p>
 */
public interface OrderQueries {

    /** Consulta o read model (projeção). Eventualmente consistente com a escrita. */
    Optional<OrderView> findById(String orderId);

    /** Lê o stream bruto de eventos do pedido — a fonte da verdade, em ordem. */
    List<OrderEventView> history(String orderId);
}
