package com.study.ecommerce.orders.application.query;

import java.time.Instant;

/**
 * Uma entrada do HISTÓRICO de eventos de um pedido (endpoint {@code /history}).
 *
 * <p>Expor o stream bruto é um superpoder do Event Sourcing: auditoria completa e
 * gratuita. Você vê EXATAMENTE o que aconteceu, em ordem, sem ter projetado nada
 * para isso de antemão.</p>
 */
public record OrderEventView(
        long sequenceNo,
        String eventType,
        Instant occurredAt,
        String payloadJson) {
}
