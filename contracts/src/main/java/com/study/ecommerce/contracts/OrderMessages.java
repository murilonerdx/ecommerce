package com.study.ecommerce.contracts;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Mensagens do contexto ORDERS.
 *
 * <ul>
 *   <li><b>Eventos</b> ({@code orders.events}): fatos que ORDERS publica.</li>
 *   <li><b>Comandos</b> ({@code orders.commands}): intenções que a SAGA envia a ORDERS.</li>
 * </ul>
 *
 * Records aninhados mantêm o contrato coeso em um arquivo só.
 */
public final class OrderMessages {

    private OrderMessages() {
    }

    // ----------------------- EVENTOS publicados por ORDERS ----------------------

    /** Pedido criado (write side) — DISPARA a saga de checkout. */
    public record OrderPlaced(
            UUID messageId,
            String orderId,
            String customerId,
            long totalCents,
            List<OrderLine> items,
            Instant occurredAt) {
    }

    /** Pedido confirmado ao fim de uma saga bem-sucedida. */
    public record OrderConfirmed(
            UUID messageId,
            String orderId,
            Instant occurredAt) {
    }

    /** Pedido cancelado (saga compensou ou falhou). */
    public record OrderCancelled(
            UUID messageId,
            String orderId,
            String reason,
            Instant occurredAt) {
    }

    // ------------------- COMANDOS enviados a ORDERS (pela saga) ------------------

    /** Ordem da saga para ORDERS confirmar o pedido. */
    public record ConfirmOrder(
            UUID messageId,
            String sagaId,
            String orderId) {
    }

    /** Ordem da saga para ORDERS cancelar o pedido (compensação). */
    public record CancelOrder(
            UUID messageId,
            String sagaId,
            String orderId,
            String reason) {
    }
}
