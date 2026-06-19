package com.study.ecommerce.orders.infrastructure.persistence;

import com.study.ecommerce.buildingblocks.eventsourcing.EventSerializer;
import com.study.ecommerce.buildingblocks.eventsourcing.EventSourcedRepository;
import com.study.ecommerce.buildingblocks.eventsourcing.EventStore;
import com.study.ecommerce.orders.application.port.out.OrderRepository;
import com.study.ecommerce.orders.domain.model.Order;
import com.study.ecommerce.orders.domain.model.OrderId;
import org.springframework.stereotype.Component;

/**
 * ADAPTER de saída: liga o PORT de domínio {@link OrderRepository} à máquina
 * genérica de event sourcing {@link EventSourcedRepository}.
 *
 * <p>Repare quão pouco código é necessário: toda a mecânica de load (replay) e save
 * (append com concorrência otimista) vem da base no {@code building-blocks}. Aqui só
 * informamos como criar um Order vazio e o nome lógico do tipo. Os métodos
 * {@code load(OrderId)}/{@code save(Order)} exigidos pelo port são exatamente os
 * herdados da base — daí a interface ser satisfeita "de graça".</p>
 */
@Component
public class OrderRepositoryAdapter
        extends EventSourcedRepository<Order, OrderId>
        implements OrderRepository {

    public OrderRepositoryAdapter(EventStore eventStore, EventSerializer serializer) {
        super(eventStore, serializer);
    }

    @Override
    protected Order createEmpty() {
        return new Order();
    }

    @Override
    protected String aggregateType() {
        return "Order";
    }
}
