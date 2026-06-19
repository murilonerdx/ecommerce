package com.study.ecommerce.orders.application.service;

import com.study.ecommerce.buildingblocks.eventsourcing.EventStore;
import com.study.ecommerce.orders.application.port.in.OrderQueries;
import com.study.ecommerce.orders.application.port.out.OrderReadModel;
import com.study.ecommerce.orders.application.query.OrderEventView;
import com.study.ecommerce.orders.application.query.OrderView;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

/**
 * Lado de LEITURA do CQRS. Não toca em agregados nem em transações de escrita.
 *
 * <ul>
 *   <li>{@link #findById} → lê a projeção (read model) no Redis: rápido, formato
 *       de tela, EVENTUALMENTE consistente.</li>
 *   <li>{@link #history} → lê o stream de eventos no event store: a verdade
 *       absoluta, em ordem, ideal para auditoria.</li>
 * </ul>
 */
@Service
public class OrderQueryService implements OrderQueries {

    private final OrderReadModel readModel;
    private final EventStore eventStore;

    public OrderQueryService(OrderReadModel readModel, EventStore eventStore) {
        this.readModel = readModel;
        this.eventStore = eventStore;
    }

    @Override
    public Optional<OrderView> findById(String orderId) {
        return readModel.findById(orderId);
    }

    @Override
    public List<OrderEventView> history(String orderId) {
        return eventStore.readStream(orderId).stream()
                .map(stored -> new OrderEventView(
                        stored.sequenceNo(),
                        stored.eventType(),
                        stored.occurredAt(),
                        stored.payloadJson()))
                .toList();
    }
}
