package com.study.ecommerce.orders.domain.model;

/**
 * Ciclo de vida do pedido.
 *
 * <pre>
 *   PENDING ──confirm()──► CONFIRMED   (saga concluída com sucesso)
 *      │
 *      └────cancel()─────► CANCELLED   (saga compensou / falhou)
 * </pre>
 *
 * As transições são guardadas pelas invariantes em {@link Order}.
 */
public enum OrderStatus {
    PENDING,
    CONFIRMED,
    CANCELLED
}
