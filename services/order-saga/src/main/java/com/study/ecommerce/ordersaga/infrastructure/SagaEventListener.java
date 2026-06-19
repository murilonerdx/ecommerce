package com.study.ecommerce.ordersaga.infrastructure;

import com.study.ecommerce.contracts.InventoryMessages;
import com.study.ecommerce.contracts.OrderMessages;
import com.study.ecommerce.contracts.PaymentMessages;
import com.study.ecommerce.contracts.ShippingMessages;
import com.study.ecommerce.contracts.Topics;
import com.study.ecommerce.ordersaga.application.OrderSagaOrchestrator;
import com.study.ecommerce.ordersaga.application.SagaRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * ADAPTER de entrada: ouve TODOS os tópicos de eventos relevantes para a saga e
 * roteia cada tipo para a transição correspondente no orquestrador.
 *
 * <p>Um único consumidor (grupo {@code order-saga}) assina os 4 tópicos de eventos.
 * Antes de processar, cada mensagem passa pela guarda de IDEMPOTÊNCIA
 * ({@code markProcessed}): como o Kafka entrega "ao menos uma vez", a mesma mensagem
 * pode chegar duas vezes (ex.: após um rebalance). Processar a segunda vez poderia
 * disparar um comando duplicado.</p>
 */
@Component
@KafkaListener(
        topics = {Topics.ORDERS_EVENTS, Topics.INVENTORY_EVENTS,
                Topics.PAYMENTS_EVENTS, Topics.SHIPPING_EVENTS},
        groupId = "order-saga")
public class SagaEventListener {

    private static final Logger log = LoggerFactory.getLogger(SagaEventListener.class);

    private final OrderSagaOrchestrator orchestrator;
    private final SagaRepository sagas;

    public SagaEventListener(OrderSagaOrchestrator orchestrator, SagaRepository sagas) {
        this.orchestrator = orchestrator;
        this.sagas = sagas;
    }

    // ----------------------------- orders.events -------------------------------

    @KafkaHandler
    public void on(OrderMessages.OrderPlaced event) {
        if (firstTime(event.messageId())) {
            orchestrator.onOrderPlaced(event);
        }
    }

    @KafkaHandler
    public void on(OrderMessages.OrderConfirmed event) {
        log.debug("Pedido {} confirmado — saga encerrada.", event.orderId());
    }

    @KafkaHandler
    public void on(OrderMessages.OrderCancelled event) {
        log.debug("Pedido {} cancelado — fim do fluxo de compensação.", event.orderId());
    }

    // ---------------------------- inventory.events -----------------------------

    @KafkaHandler
    public void on(InventoryMessages.StockReserved event) {
        if (firstTime(event.messageId())) {
            orchestrator.onStockReserved(event);
        }
    }

    @KafkaHandler
    public void on(InventoryMessages.StockRejected event) {
        if (firstTime(event.messageId())) {
            orchestrator.onStockRejected(event);
        }
    }

    // ----------------------------- payments.events -----------------------------

    @KafkaHandler
    public void on(PaymentMessages.PaymentApproved event) {
        if (firstTime(event.messageId())) {
            orchestrator.onPaymentApproved(event);
        }
    }

    @KafkaHandler
    public void on(PaymentMessages.PaymentDeclined event) {
        if (firstTime(event.messageId())) {
            orchestrator.onPaymentDeclined(event);
        }
    }

    // ----------------------------- shipping.events -----------------------------

    @KafkaHandler
    public void on(ShippingMessages.ShippingScheduled event) {
        if (firstTime(event.messageId())) {
            orchestrator.onShippingScheduled(event);
        }
    }

    @KafkaHandler
    public void on(ShippingMessages.ShippingFailed event) {
        if (firstTime(event.messageId())) {
            orchestrator.onShippingFailed(event);
        }
    }

    @KafkaHandler(isDefault = true)
    public void other(Object payload) {
        log.debug("Mensagem ignorada pela saga: {}", payload.getClass());
    }

    private boolean firstTime(UUID messageId) {
        boolean fresh = sagas.markProcessed(messageId);
        if (!fresh) {
            log.info("Mensagem {} já processada — ignorando (idempotência).", messageId);
        }
        return fresh;
    }
}
