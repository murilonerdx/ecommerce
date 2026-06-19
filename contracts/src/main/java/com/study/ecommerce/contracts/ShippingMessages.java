package com.study.ecommerce.contracts;

import java.util.UUID;

/**
 * Mensagens do contexto SHIPPING.
 *
 * <p>Fluxo: a saga manda {@code ScheduleShipping}; shipping responde
 * {@code ShippingScheduled} (com código de rastreio) ou {@code ShippingFailed}.</p>
 */
public final class ShippingMessages {

    private ShippingMessages() {
    }

    // ---------------------------- COMANDOS (saga → shipping) --------------------

    /** Agende o envio do pedido. */
    public record ScheduleShipping(
            UUID messageId,
            String sagaId,
            String orderId) {
    }

    // ----------------------------- EVENTOS (shipping → saga) --------------------

    /** Envio agendado com código de rastreio. */
    public record ShippingScheduled(
            UUID messageId,
            String sagaId,
            String orderId,
            String trackingCode) {
    }

    /** Falha ao agendar envio — dispara compensação. */
    public record ShippingFailed(
            UUID messageId,
            String sagaId,
            String orderId,
            String reason) {
    }
}
