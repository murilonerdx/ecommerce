package com.study.ecommerce.orders.application.service;

import com.study.ecommerce.buildingblocks.ddd.DomainEvent;
import com.study.ecommerce.contracts.Topics;
import com.study.ecommerce.orders.application.port.in.PlaceOrderCommand;
import com.study.ecommerce.orders.application.port.in.PlaceOrderUseCase;
import com.study.ecommerce.orders.application.port.out.OrderRepository;
import com.study.ecommerce.orders.application.port.out.OutboxPort;
import com.study.ecommerce.orders.domain.model.Order;
import com.study.ecommerce.orders.domain.model.OrderId;
import com.study.ecommerce.orders.domain.model.OrderItem;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Caso de uso de ESCRITA: criar pedido. Implementa {@link PlaceOrderUseCase}.
 *
 * <p>Note como o handler é FINO: ele só orquestra. A regra ("pedido precisa de
 * itens") está no agregado {@code Order.place()}. Aqui fazemos:</p>
 * <ol>
 *   <li>Montar o agregado (que gera o evento {@code OrderPlacedEvent}).</li>
 *   <li>Persistir os eventos no event store (via {@code repository.save}).</li>
 *   <li>Enfileirar o evento de integração na OUTBOX — tudo na MESMA transação
 *       ({@code @Transactional}). Assim event store e outbox commitam juntos.</li>
 * </ol>
 */
@Service
public class PlaceOrderService implements PlaceOrderUseCase {

    private final OrderRepository repository;
    private final OutboxPort outbox;
    private final IntegrationEventMapper mapper;

    public PlaceOrderService(OrderRepository repository, OutboxPort outbox, IntegrationEventMapper mapper) {
        this.repository = repository;
        this.outbox = outbox;
        this.mapper = mapper;
    }

    @Override
    @Transactional
    public OrderId placeOrder(PlaceOrderCommand command) {
        OrderId id = OrderId.newId();

        List<OrderItem> items = command.items().stream()
                .map(i -> new OrderItem(i.sku(), i.quantity(), i.unitPriceCents()))
                .toList();

        Order order = Order.place(id, command.customerId(), items);

        // Captura os eventos ANTES de salvar (save limpa o buffer de mudanças).
        List<DomainEvent> emitted = order.changes();
        repository.save(order);

        // Mesma transação: enfileira os eventos de integração na outbox.
        for (DomainEvent event : emitted) {
            Object integrationEvent = mapper.toIntegrationEvent(event);
            if (integrationEvent != null) {
                outbox.enqueue(Topics.ORDERS_EVENTS, id.toString(), integrationEvent);
            }
        }
        return id;
    }
}
