package com.study.ecommerce.orders.application.query;

import java.util.List;

/**
 * READ MODEL do pedido — o formato OTIMIZADO PARA LEITURA do CQRS.
 *
 * <p>Diferente do agregado {@code Order} (write model): aqui o total já vem
 * calculado e desnormalizado, pronto para a tela. Esta projeção vive no Redis e é
 * atualizada de forma assíncrona ao consumir os eventos — por isso é
 * EVENTUALMENTE CONSISTENTE com o event store. Veja docs/03-cqrs e docs/07-cap.</p>
 *
 * @param version sequence_no do último evento aplicado — torna a projeção idempotente
 */
public record OrderView(
        String orderId,
        String customerId,
        String status,
        long totalCents,
        List<OrderLineView> items,
        long version) {
}
