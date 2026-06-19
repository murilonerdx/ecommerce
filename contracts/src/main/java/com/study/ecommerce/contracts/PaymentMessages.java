package com.study.ecommerce.contracts;

import java.util.UUID;

/**
 * Mensagens do contexto PAYMENTS.
 *
 * <p>Fluxo: a saga manda {@code ProcessPayment}; payments responde
 * {@code PaymentApproved} ou {@code PaymentDeclined}. Uma recusa força a saga a
 * COMPENSAR os passos anteriores (liberar estoque, cancelar pedido).</p>
 */
public final class PaymentMessages {

    private PaymentMessages() {
    }

    // ---------------------------- COMANDOS (saga → payments) --------------------

    /** Cobre o cliente pelo valor do pedido. */
    public record ProcessPayment(
            UUID messageId,
            String sagaId,
            String orderId,
            String customerId,
            long amountCents) {
    }

    // ----------------------------- EVENTOS (payments → saga) --------------------

    /** Pagamento aprovado. */
    public record PaymentApproved(
            UUID messageId,
            String sagaId,
            String orderId,
            String transactionId) {
    }

    /** Pagamento recusado — dispara compensação na saga. */
    public record PaymentDeclined(
            UUID messageId,
            String sagaId,
            String orderId,
            String reason) {
    }
}
