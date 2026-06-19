package com.study.ecommerce.ordersaga.domain;

import com.study.ecommerce.contracts.OrderLine;

import java.util.List;

/**
 * Dados que a saga precisa LEMBRAR para coordenar e compensar.
 *
 * <p>Guardamos os itens porque a COMPENSAÇÃO {@code ReleaseStock} precisa saber o
 * que liberar; e o valor/cliente porque o passo {@code ProcessPayment} precisa
 * deles. A saga é STATEFUL: sem esse contexto, ela não conseguiria desfazer.</p>
 */
public record SagaPayload(
        String orderId,
        String customerId,
        long amountCents,
        List<OrderLine> items) {
}
