package com.study.ecommerce.orders.domain.model;

import java.util.UUID;

/**
 * Identidade do agregado Order — um VALUE OBJECT.
 *
 * <p>Por que não usar {@code UUID} cru? Tipar a identidade evita trocar
 * acidentalmente um {@code orderId} por um {@code customerId} (ambos seriam UUID).
 * O compilador passa a nos proteger. É o conceito de "tiny types" do DDD.</p>
 */
public record OrderId(UUID value) {

    public OrderId {
        if (value == null) {
            throw new IllegalArgumentException("OrderId não pode ser nulo");
        }
    }

    public static OrderId newId() {
        return new OrderId(UUID.randomUUID());
    }

    public static OrderId of(String raw) {
        return new OrderId(UUID.fromString(raw));
    }

    /** Usado como chave do stream no event store e como chave de partição no Kafka. */
    @Override
    public String toString() {
        return value.toString();
    }
}
