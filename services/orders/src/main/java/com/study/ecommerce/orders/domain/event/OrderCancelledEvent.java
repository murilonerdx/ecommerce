package com.study.ecommerce.orders.domain.event;

import com.study.ecommerce.buildingblocks.ddd.DomainEvent;

import java.time.Instant;
import java.util.UUID;

/** Fato: o pedido foi cancelado (compensação da saga ou falha de um passo). */
public record OrderCancelledEvent(
        UUID eventId,
        String orderId,
        String reason,
        Instant occurredAt) implements DomainEvent {
}
