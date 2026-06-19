package com.study.ecommerce.orders.application.service;

import com.study.ecommerce.buildingblocks.ddd.DomainEvent;
import com.study.ecommerce.contracts.OrderLine;
import com.study.ecommerce.contracts.OrderMessages;
import com.study.ecommerce.orders.domain.event.OrderCancelledEvent;
import com.study.ecommerce.orders.domain.event.OrderConfirmedEvent;
import com.study.ecommerce.orders.domain.event.OrderPlacedEvent;
import com.study.ecommerce.orders.domain.model.OrderItem;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

/**
 * Traduz EVENTOS DE DOMÍNIO (internos, ricos) em EVENTOS DE INTEGRAÇÃO (externos,
 * do pacote {@code contracts}) publicados no Kafka.
 *
 * <p>Por que separar? Os eventos internos podem mudar livremente (refactor do
 * domínio) sem quebrar consumidores externos. O contrato de integração é estável e
 * versionado à parte. É a fronteira "Anti-Corruption" entre o que é nosso e o que
 * o mundo vê.</p>
 */
@Component
public class IntegrationEventMapper {

    /** Retorna o evento de integração correspondente, ou {@code null} se não houver. */
    public Object toIntegrationEvent(DomainEvent event) {
        if (event instanceof OrderPlacedEvent e) {
            List<OrderLine> lines = e.items().stream()
                    .map(i -> new OrderLine(i.sku(), i.quantity(), i.unitPriceCents()))
                    .toList();
            long total = e.items().stream().mapToLong(OrderItem::subtotalCents).sum();
            return new OrderMessages.OrderPlaced(
                    UUID.randomUUID(), e.orderId(), e.customerId(), total, lines, e.occurredAt());
        }
        if (event instanceof OrderConfirmedEvent e) {
            return new OrderMessages.OrderConfirmed(UUID.randomUUID(), e.orderId(), e.occurredAt());
        }
        if (event instanceof OrderCancelledEvent e) {
            return new OrderMessages.OrderCancelled(
                    UUID.randomUUID(), e.orderId(), e.reason(), e.occurredAt());
        }
        return null;
    }
}
