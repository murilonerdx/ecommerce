package com.study.ecommerce.inventory;

import com.study.ecommerce.contracts.InventoryMessages;
import com.study.ecommerce.contracts.Topics;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Atende os comandos da saga sobre estoque.
 *
 * <ul>
 *   <li>{@code ReserveStock} → tenta reservar; responde {@code StockReserved} ou
 *       {@code StockRejected} (este último faz a saga cancelar o pedido).</li>
 *   <li>{@code ReleaseStock} → COMPENSAÇÃO: devolve o estoque reservado (não há
 *       evento de resposta; é o "desfazer" de um passo anterior).</li>
 * </ul>
 */
@Component
@KafkaListener(topics = Topics.INVENTORY_COMMANDS, groupId = "inventory")
public class InventoryCommandListener {

    private static final Logger log = LoggerFactory.getLogger(InventoryCommandListener.class);

    private final KafkaTemplate<String, Object> kafka;
    private final InventoryService inventory;
    private final RedisIdempotency idempotency;

    public InventoryCommandListener(KafkaTemplate<String, Object> kafka,
                                    InventoryService inventory,
                                    RedisIdempotency idempotency) {
        this.kafka = kafka;
        this.inventory = inventory;
        this.idempotency = idempotency;
    }

    @KafkaHandler
    public void on(InventoryMessages.ReserveStock command) {
        if (!idempotency.firstTime("inventory", command.messageId())) {
            return;
        }
        String rejection = inventory.reserve(command.items());
        if (rejection == null) {
            log.info("Estoque RESERVADO para pedido {}", command.orderId());
            kafka.send(Topics.INVENTORY_EVENTS, command.orderId(),
                    new InventoryMessages.StockReserved(
                            UUID.randomUUID(), command.sagaId(), command.orderId()));
        } else {
            log.warn("Estoque RECUSADO para pedido {}: {}", command.orderId(), rejection);
            kafka.send(Topics.INVENTORY_EVENTS, command.orderId(),
                    new InventoryMessages.StockRejected(
                            UUID.randomUUID(), command.sagaId(), command.orderId(), rejection));
        }
    }

    @KafkaHandler
    public void on(InventoryMessages.ReleaseStock command) {
        if (!idempotency.firstTime("inventory", command.messageId())) {
            return;
        }
        inventory.release(command.items());
        log.info("Estoque LIBERADO (compensação) para pedido {}", command.orderId());
    }

    @KafkaHandler(isDefault = true)
    public void other(Object payload) {
        log.debug("Mensagem ignorada por inventory: {}", payload.getClass());
    }
}
