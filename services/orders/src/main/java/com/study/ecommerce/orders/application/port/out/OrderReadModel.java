package com.study.ecommerce.orders.application.port.out;

import com.study.ecommerce.orders.application.query.OrderView;

import java.util.Optional;

/**
 * PORT DE SAÍDA: o READ MODEL (projeção CQRS).
 *
 * <p>Escrito pela projeção (ao consumir eventos) e lido pelas queries. O adapter
 * concreto guarda em Redis. Trocar por Elasticsearch/Mongo seria só um novo
 * adapter — a aplicação não muda.</p>
 */
public interface OrderReadModel {

    void save(OrderView view);

    Optional<OrderView> findById(String orderId);
}
