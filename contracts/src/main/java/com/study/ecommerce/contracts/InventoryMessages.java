package com.study.ecommerce.contracts;

import java.util.List;
import java.util.UUID;

/**
 * Mensagens do contexto INVENTORY.
 *
 * <p>Fluxo: a saga manda {@code ReserveStock}; o inventory responde
 * {@code StockReserved} (sucesso) ou {@code StockRejected} (sem estoque). Na
 * compensação, a saga manda {@code ReleaseStock} para devolver o reservado.</p>
 */
public final class InventoryMessages {

    private InventoryMessages() {
    }

    // --------------------------- COMANDOS (saga → inventory) --------------------

    /** Reserve estoque para um pedido (passo "tentar" da saga). */
    public record ReserveStock(
            UUID messageId,
            String sagaId,
            String orderId,
            List<OrderLine> items) {
    }

    /** Libere o estoque reservado (passo "compensar" da saga). */
    public record ReleaseStock(
            UUID messageId,
            String sagaId,
            String orderId,
            List<OrderLine> items) {
    }

    // ---------------------------- EVENTOS (inventory → saga) --------------------

    /** Estoque reservado com sucesso. */
    public record StockReserved(
            UUID messageId,
            String sagaId,
            String orderId) {
    }

    /** Reserva recusada (estoque insuficiente) — leva à compensação/cancelamento. */
    public record StockRejected(
            UUID messageId,
            String sagaId,
            String orderId,
            String reason) {
    }
}
