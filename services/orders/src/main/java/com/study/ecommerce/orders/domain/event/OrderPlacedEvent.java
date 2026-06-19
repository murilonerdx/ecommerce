package com.study.ecommerce.orders.domain.event;

import com.study.ecommerce.buildingblocks.ddd.DomainEvent;
import com.study.ecommerce.orders.domain.model.OrderItem;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Fato: um pedido foi criado. É o PRIMEIRO evento do stream de todo Order e o que
 * dispara a saga de checkout (depois de virar o evento de integração OrderPlaced).
 */
public record OrderPlacedEvent(
        UUID eventId,
        String orderId,
        String customerId,
        List<OrderItem> items,
        Instant occurredAt) implements DomainEvent {
}
