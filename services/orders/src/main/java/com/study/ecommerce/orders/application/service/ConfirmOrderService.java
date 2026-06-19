package com.study.ecommerce.orders.application.service;

import com.study.ecommerce.buildingblocks.ddd.DomainEvent;
import com.study.ecommerce.contracts.Topics;
import com.study.ecommerce.orders.application.OrderNotFoundException;
import com.study.ecommerce.orders.application.port.in.ConfirmOrderUseCase;
import com.study.ecommerce.orders.application.port.out.OrderRepository;
import com.study.ecommerce.orders.application.port.out.OutboxPort;
import com.study.ecommerce.orders.domain.model.Order;
import com.study.ecommerce.orders.domain.model.OrderId;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Caso de uso de ESCRITA: confirmar pedido (disparado pela saga).
 *
 * <p>Ciclo clássico do event sourcing: <b>load → comportamento → save</b>. O
 * {@code load} reconstrói o agregado por replay; {@code confirm()} valida e gera o
 * evento; {@code save} faz o append com concorrência otimista.</p>
 */
@Service
public class ConfirmOrderService implements ConfirmOrderUseCase {

    private final OrderRepository repository;
    private final OutboxPort outbox;
    private final IntegrationEventMapper mapper;

    public ConfirmOrderService(OrderRepository repository, OutboxPort outbox, IntegrationEventMapper mapper) {
        this.repository = repository;
        this.outbox = outbox;
        this.mapper = mapper;
    }

    @Override
    @Transactional
    public void confirm(String orderId) {
        Order order = repository.load(OrderId.of(orderId))
                .orElseThrow(() -> new OrderNotFoundException(orderId));

        order.confirm();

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
