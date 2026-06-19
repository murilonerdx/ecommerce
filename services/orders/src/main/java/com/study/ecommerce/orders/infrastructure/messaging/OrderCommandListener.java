package com.study.ecommerce.orders.infrastructure.messaging;

import com.study.ecommerce.contracts.OrderMessages;
import com.study.ecommerce.contracts.Topics;
import com.study.ecommerce.orders.application.port.in.CancelOrderUseCase;
import com.study.ecommerce.orders.application.port.in.ConfirmOrderUseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * ADAPTER DE ENTRADA via Kafka: recebe COMANDOS da saga no tópico
 * {@code orders.commands} e os encaminha aos casos de uso.
 *
 * <p>A anotação a nível de classe + {@link KafkaHandler} por tipo é o jeito idiomático
 * do Spring Kafka de rotear vários tipos de mensagem em um mesmo tópico: o
 * {@code JsonDeserializer} reconstrói o objeto pelo cabeçalho de tipo e o Spring
 * chama o método cujo parâmetro casa com o tipo.</p>
 *
 * <p>Os casos de uso são idempotentes (confirm/cancel não geram evento se já estão
 * no estado), o que torna seguro o reprocessamento (entrega at-least-once).</p>
 */
@Component
@KafkaListener(topics = Topics.ORDERS_COMMANDS, groupId = "orders-command-handlers")
public class OrderCommandListener {

    private static final Logger log = LoggerFactory.getLogger(OrderCommandListener.class);

    private final ConfirmOrderUseCase confirmOrder;
    private final CancelOrderUseCase cancelOrder;

    public OrderCommandListener(ConfirmOrderUseCase confirmOrder, CancelOrderUseCase cancelOrder) {
        this.confirmOrder = confirmOrder;
        this.cancelOrder = cancelOrder;
    }

    @KafkaHandler
    public void on(OrderMessages.ConfirmOrder command) {
        log.info("Comando ConfirmOrder recebido: order={}", command.orderId());
        confirmOrder.confirm(command.orderId());
    }

    @KafkaHandler
    public void on(OrderMessages.CancelOrder command) {
        log.info("Comando CancelOrder recebido: order={} motivo={}", command.orderId(), command.reason());
        cancelOrder.cancel(command.orderId(), command.reason());
    }

    /** Mensagens de tipo inesperado não derrubam o consumidor. */
    @KafkaHandler(isDefault = true)
    public void unknown(Object payload) {
        log.warn("Mensagem desconhecida em {}: {}", Topics.ORDERS_COMMANDS, payload.getClass());
    }
}
