package com.study.ecommerce.ordersaga.domain;

/**
 * Uma instância viva da saga — um checkout em andamento.
 *
 * <p>Correlacionada pelo {@code orderId} (único). O {@code sagaId} identifica a
 * execução e viaja em todos os comandos/eventos para rastreabilidade.</p>
 */
public class SagaInstance {

    private final String sagaId;
    private final String orderId;
    private SagaState state;
    private final SagaPayload payload;

    public SagaInstance(String sagaId, String orderId, SagaState state, SagaPayload payload) {
        this.sagaId = sagaId;
        this.orderId = orderId;
        this.state = state;
        this.payload = payload;
    }

    public String sagaId() {
        return sagaId;
    }

    public String orderId() {
        return orderId;
    }

    public SagaState state() {
        return state;
    }

    public void moveTo(SagaState next) {
        this.state = next;
    }

    public SagaPayload payload() {
        return payload;
    }
}
