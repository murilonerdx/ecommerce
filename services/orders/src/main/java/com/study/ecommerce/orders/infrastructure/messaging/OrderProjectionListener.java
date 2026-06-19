package com.study.ecommerce.orders.infrastructure.messaging;

import com.study.ecommerce.contracts.OrderMessages;
import com.study.ecommerce.contracts.Topics;
import com.study.ecommerce.orders.application.port.out.OrderReadModel;
import com.study.ecommerce.orders.application.query.OrderLineView;
import com.study.ecommerce.orders.application.query.OrderView;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * A PROJEÇÃO do CQRS: consome os eventos de {@code orders.events} e mantém o READ
 * MODEL (Redis) atualizado.
 *
 * <p>Este é o elo que torna o sistema EVENTUALMENTE CONSISTENTE: entre o
 * {@code POST /orders} (escrita no event store) e a projeção aparecer no Redis há
 * uma janela (outbox → Kafka → este consumidor). É por isso que um GET imediato
 * após criar pode retornar 404 por alguns milissegundos — "read-your-writes" não é
 * garantido aqui de graça. Veja docs/03-cqrs e docs/07-cap.</p>
 *
 * <p>Note que orders PUBLICA e também CONSOME {@code orders.events} (em grupos
 * diferentes): a saga usa o mesmo tópico para reagir ao OrderPlaced.</p>
 */
@Component
@KafkaListener(topics = Topics.ORDERS_EVENTS, groupId = "orders-projection")
public class OrderProjectionListener {

    private static final Logger log = LoggerFactory.getLogger(OrderProjectionListener.class);

    private final OrderReadModel readModel;

    public OrderProjectionListener(OrderReadModel readModel) {
        this.readModel = readModel;
    }

    @KafkaHandler
    public void on(OrderMessages.OrderPlaced event) {
        List<OrderLineView> items = event.items().stream()
                .map(l -> new OrderLineView(
                        l.sku(), l.quantity(), l.unitPriceCents(),
                        (long) l.quantity() * l.unitPriceCents()))
                .toList();
        readModel.save(new OrderView(
                event.orderId(), event.customerId(), "PENDING", event.totalCents(), items, 1));
        log.info("Projeção: pedido {} criado (PENDING)", event.orderId());
    }

    @KafkaHandler
    public void on(OrderMessages.OrderConfirmed event) {
        updateStatus(event.orderId(), "CONFIRMED");
    }

    @KafkaHandler
    public void on(OrderMessages.OrderCancelled event) {
        updateStatus(event.orderId(), "CANCELLED");
    }

    @KafkaHandler(isDefault = true)
    public void other(Object payload) {
        log.debug("Evento ignorado pela projeção: {}", payload.getClass());
    }

    private void updateStatus(String orderId, String status) {
        readModel.findById(orderId).ifPresent(current ->
                readModel.save(new OrderView(
                        current.orderId(), current.customerId(), status,
                        current.totalCents(), current.items(), current.version() + 1)));
        log.info("Projeção: pedido {} → {}", orderId, status);
    }
}
