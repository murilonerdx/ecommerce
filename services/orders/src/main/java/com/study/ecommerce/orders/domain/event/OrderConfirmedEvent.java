package com.study.ecommerce.orders.domain.event;

import com.study.ecommerce.buildingblocks.ddd.DomainEvent;

import java.time.Instant;
import java.util.UUID;

/** Fato: o pedido foi confirmado (saga concluída com sucesso). */
public record OrderConfirmedEvent(
        UUID eventId,
        String orderId,
        Instant occurredAt) implements DomainEvent {
}
