package com.study.ecommerce.orders.application.service;

import com.study.ecommerce.buildingblocks.ddd.DomainEvent;
import com.study.ecommerce.contracts.Topics;
import com.study.ecommerce.orders.application.OrderNotFoundException;
import com.study.ecommerce.orders.application.port.in.CancelOrderUseCase;
import com.study.ecommerce.orders.application.port.out.OrderRepository;
import com.study.ecommerce.orders.application.port.out.OutboxPort;
import com.study.ecommerce.orders.domain.model.Order;
import com.study.ecommerce.orders.domain.model.OrderId;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Caso de uso de ESCRITA: cancelar pedido (disparado pela COMPENSAÇÃO da saga
 * quando pagamento/estoque falham).
 */
@Service
public class CancelOrderService implements CancelOrderUseCase {

    private final OrderRepository repository;
    private final OutboxPort outbox;
    private final IntegrationEventMapper mapper;

    public CancelOrderService(OrderRepository repository, OutboxPort outbox, IntegrationEventMapper mapper) {
        this.repository = repository;
        this.outbox = outbox;
        this.mapper = mapper;
    }

    @Override
    @Transactional
    public void cancel(String orderId, String reason) {
        Order order = repository.load(OrderId.of(orderId))
                .orElseThrow(() -> new OrderNotFoundException(orderId));

        order.cancel(reason);

        List<DomainEvent> emitted = order.changes();
        repository.save(order);

        for (DomainEvent event : emitted) {
            Object integrationEvent = mapper.toIntegrationEvent(event);
            if (integrationEvent != null) {
                outbox.enqueue(Topics.ORDERS_EVENTS, orderId, integrationEvent);
            }
        }
    }
}
