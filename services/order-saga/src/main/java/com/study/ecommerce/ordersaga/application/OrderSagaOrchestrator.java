package com.study.ecommerce.ordersaga.application;

import com.study.ecommerce.buildingblocks.messaging.MessagePublisher;
import com.study.ecommerce.contracts.InventoryMessages;
import com.study.ecommerce.contracts.OrderMessages;
import com.study.ecommerce.contracts.PaymentMessages;
import com.study.ecommerce.contracts.ShippingMessages;
import com.study.ecommerce.contracts.Topics;
import com.study.ecommerce.ordersaga.domain.SagaInstance;
import com.study.ecommerce.ordersaga.domain.SagaPayload;
import com.study.ecommerce.ordersaga.domain.SagaState;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.UUID;

/**
 * O ORQUESTRADOR da saga de checkout.
 *
 * <p>Padrão ORCHESTRATION (vs. choreography): um coordenador central decide o
 * próximo passo. Vantagem: o fluxo fica explícito e fácil de auditar AQUI, em um só
 * lugar. Desvantagem: acopla o coordenador a todos os participantes. (Na
 * choreography cada serviço reagiria a eventos sem um maestro — mais desacoplado,
 * porém o fluxo fica "espalhado". Veja docs/05-sagas.)</p>
 *
 * <p>Cada método é uma TRANSIÇÃO da máquina de estados, disparada por um evento de
 * resposta de um participante. O orquestrador então (a) atualiza o estado durável e
 * (b) emite o próximo comando — ou um comando de COMPENSAÇÃO em caso de falha.</p>
 */
@Service
public class OrderSagaOrchestrator {

    private static final Logger log = LoggerFactory.getLogger(OrderSagaOrchestrator.class);

    private final SagaRepository sagas;
    private final MessagePublisher publisher;

    public OrderSagaOrchestrator(SagaRepository sagas, MessagePublisher publisher) {
        this.sagas = sagas;
        this.publisher = publisher;
    }

    // ============================ INÍCIO DA SAGA ===============================

    /** OrderPlaced (de orders) → cria a saga e pede a reserva de estoque. */
    public void onOrderPlaced(OrderMessages.OrderPlaced event) {
        if (sagas.findByOrderId(event.orderId()).isPresent()) {
            return; // saga já iniciada (start idempotente)
        }
        SagaPayload payload = new SagaPayload(
                event.orderId(), event.customerId(), event.totalCents(), event.items());
        SagaInstance saga = new SagaInstance(
                UUID.randomUUID().toString(), event.orderId(), SagaState.STARTED, payload);
        sagas.insert(saga);
        log.info("[SAGA {}] iniciada para pedido {}", saga.sagaId(), event.orderId());

        // Passo 1: tentar reservar estoque.
        publisher.publish(Topics.INVENTORY_COMMANDS, event.orderId(),
                new InventoryMessages.ReserveStock(
                        UUID.randomUUID(), saga.sagaId(), event.orderId(), event.items()));
    }

    // ============================ CAMINHO FELIZ ================================

    /** StockReserved → avança e pede o pagamento. */
    public void onStockReserved(InventoryMessages.StockReserved event) {
        SagaInstance saga = require(event.orderId());
        sagas.updateState(event.orderId(), SagaState.STOCK_RESERVED);
        log.info("[SAGA {}] estoque reservado; solicitando pagamento", saga.sagaId());

        publisher.publish(Topics.PAYMENTS_COMMANDS, event.orderId(),
                new PaymentMessages.ProcessPayment(
                        UUID.randomUUID(), saga.sagaId(), event.orderId(),
                        saga.payload().customerId(), saga.payload().amountCents()));
    }

    /** PaymentApproved → avança e pede o agendamento do envio. */
    public void onPaymentApproved(PaymentMessages.PaymentApproved event) {
        SagaInstance saga = require(event.orderId());
        sagas.updateState(event.orderId(), SagaState.PAYMENT_APPROVED);
        log.info("[SAGA {}] pagamento aprovado; agendando envio", saga.sagaId());

        publisher.publish(Topics.SHIPPING_COMMANDS, event.orderId(),
                new ShippingMessages.ScheduleShipping(
                        UUID.randomUUID(), saga.sagaId(), event.orderId()));
    }

    /** ShippingScheduled → último passo: manda CONFIRMAR o pedido. Saga completa. */
    public void onShippingScheduled(ShippingMessages.ShippingScheduled event) {
        SagaInstance saga = require(event.orderId());
        sagas.updateState(event.orderId(), SagaState.SHIPPING_SCHEDULED);

        publisher.publish(Topics.ORDERS_COMMANDS, event.orderId(),
                new OrderMessages.ConfirmOrder(UUID.randomUUID(), saga.sagaId(), event.orderId()));

        sagas.updateState(event.orderId(), SagaState.COMPLETED);
        log.info("[SAGA {}] COMPLETA — pedido {} confirmado", saga.sagaId(), event.orderId());
    }

    // ======================= CAMINHOS DE COMPENSAÇÃO ===========================

    /** StockRejected → nada a desfazer ainda; só cancela o pedido. */
    public void onStockRejected(InventoryMessages.StockRejected event) {
        SagaInstance saga = require(event.orderId());
        sagas.updateState(event.orderId(), SagaState.CANCELLED);
        log.warn("[SAGA {}] estoque RECUSADO ({}); cancelando pedido", saga.sagaId(), event.reason());

        publisher.publish(Topics.ORDERS_COMMANDS, event.orderId(),
                new OrderMessages.CancelOrder(UUID.randomUUID(), saga.sagaId(), event.orderId(),
                        "Estoque insuficiente: " + event.reason()));
    }

    /** PaymentDeclined → COMPENSA o estoque (libera) e cancela o pedido. */
    public void onPaymentDeclined(PaymentMessages.PaymentDeclined event) {
        SagaInstance saga = require(event.orderId());
        sagas.updateState(event.orderId(), SagaState.COMPENSATING);
        log.warn("[SAGA {}] pagamento RECUSADO ({}); compensando", saga.sagaId(), event.reason());

        // Compensação do passo já efetivado (a reserva de estoque):
        publisher.publish(Topics.INVENTORY_COMMANDS, event.orderId(),
                new InventoryMessages.ReleaseStock(
                        UUID.randomUUID(), saga.sagaId(), event.orderId(), saga.payload().items()));

        publisher.publish(Topics.ORDERS_COMMANDS, event.orderId(),
                new OrderMessages.CancelOrder(UUID.randomUUID(), saga.sagaId(), event.orderId(),
                        "Pagamento recusado: " + event.reason()));

        sagas.updateState(event.orderId(), SagaState.CANCELLED);
    }

    /**
     * ShippingFailed → compensa estoque (e, em produção, ESTORNARIA o pagamento —
     * não modelamos um comando de refund neste lab; fica como exercício).
     */
    public void onShippingFailed(ShippingMessages.ShippingFailed event) {
        SagaInstance saga = require(event.orderId());
        sagas.updateState(event.orderId(), SagaState.COMPENSATING);
        log.warn("[SAGA {}] envio FALHOU ({}); compensando", saga.sagaId(), event.reason());

        publisher.publish(Topics.INVENTORY_COMMANDS, event.orderId(),
                new InventoryMessages.ReleaseStock(
                        UUID.randomUUID(), saga.sagaId(), event.orderId(), saga.payload().items()));
        // TODO (exercício): publicar RefundPayment para estornar o pagamento aprovado.
        publisher.publish(Topics.ORDERS_COMMANDS, event.orderId(),
                new OrderMessages.CancelOrder(UUID.randomUUID(), saga.sagaId(), event.orderId(),
                        "Falha no envio: " + event.reason()));

        sagas.updateState(event.orderId(), SagaState.CANCELLED);
    }

    private SagaInstance require(String orderId) {
        return sagas.findByOrderId(orderId).orElseThrow(() ->
                new IllegalStateException("Saga inexistente para o pedido " + orderId
                        + " (evento fora de ordem ou pedido desconhecido?)"));
    }
}
