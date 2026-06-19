package com.study.ecommerce.ordersaga.domain;

/**
 * Estados da SAGA de checkout (máquina de estados).
 *
 * <pre>
 *  Caminho feliz:
 *    STARTED → STOCK_RESERVED → PAYMENT_APPROVED → SHIPPING_SCHEDULED → COMPLETED
 *
 *  Caminhos de falha (compensação — "desfazer" semântico):
 *    STARTED        --StockRejected-->                         CANCELLED
 *    STOCK_RESERVED --PaymentDeclined--> COMPENSATING -------> CANCELLED
 * </pre>
 *
 * A saga NUNCA faz rollback de transação (impossível entre serviços distintos):
 * ela emite COMANDOS DE COMPENSAÇÃO que revertem o efeito (ex.: ReleaseStock
 * desfaz ReserveStock).
 */
public enum SagaState {
    STARTED,
    STOCK_RESERVED,
    PAYMENT_APPROVED,
    SHIPPING_SCHEDULED,
    COMPLETED,
    COMPENSATING,
    CANCELLED
}
