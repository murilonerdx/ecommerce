package com.study.ecommerce.orders.application.port.out;

import com.study.ecommerce.orders.domain.model.Order;
import com.study.ecommerce.orders.domain.model.OrderId;

import java.util.Optional;

/**
 * PORT DE SAÍDA (driven port): persistência do agregado Order.
 *
 * <p>A aplicação fala nesta linguagem de domínio ("carregue/salve um Order"). O
 * adapter concreto traduz isso para appends e replays no event store. Note que a
 * interface NÃO menciona eventos nem SQL — o domínio ignora COMO é persistido.</p>
 */
public interface OrderRepository {

    /** Reconstrói o agregado a partir do seu histórico de eventos. */
    Optional<Order> load(OrderId id);

    /** Persiste os eventos novos do agregado (com concorrência otimista). */
    void save(Order order);
}
