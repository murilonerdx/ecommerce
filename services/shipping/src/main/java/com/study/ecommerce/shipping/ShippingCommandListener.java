package com.study.ecommerce.shipping;

import com.study.ecommerce.contracts.ShippingMessages;
import com.study.ecommerce.contracts.Topics;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Atende {@code ScheduleShipping} e responde {@code ShippingScheduled} com um código
 * de rastreio. Último passo do caminho feliz da saga — após isso, a saga manda
 * confirmar o pedido.
 *
 * <p>Aqui o envio SEMPRE dá certo (para o caminho feliz ser determinístico). O
 * evento {@code ShippingFailed} existe no contrato e é tratado pela saga, mas não é
 * emitido neste lab — fica como exercício você introduzir uma falha e observar a
 * compensação completa (estoque + pedido).</p>
 */
@Component
@KafkaListener(topics = Topics.SHIPPING_COMMANDS, groupId = "shipping")
public class ShippingCommandListener {

    private static final Logger log = LoggerFactory.getLogger(ShippingCommandListener.class);

    private final KafkaTemplate<String, Object> kafka;
    private final RedisIdempotency idempotency;

    public ShippingCommandListener(KafkaTemplate<String, Object> kafka, RedisIdempotency idempotency) {
        this.kafka = kafka;
        this.idempotency = idempotency;
    }

    @KafkaHandler
    public void on(ShippingMessages.ScheduleShipping command) {
        if (!idempotency.firstTime("shipping", command.messageId())) {
            return;
        }
        String trackingCode = "TRACK-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        log.info("Envio AGENDADO para pedido {} rastreio={}", command.orderId(), trackingCode);

        kafka.send(Topics.SHIPPING_EVENTS, command.orderId(),
                new ShippingMessages.ShippingScheduled(
                        UUID.randomUUID(), command.sagaId(), command.orderId(), trackingCode));
    }

    @KafkaHandler(isDefault = true)
    public void other(Object payload) {
        log.debug("Mensagem ignorada por shipping: {}", payload.getClass());
    }
}
