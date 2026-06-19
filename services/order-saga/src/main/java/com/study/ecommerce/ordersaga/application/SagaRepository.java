package com.study.ecommerce.ordersaga.application;

import com.study.ecommerce.ordersaga.domain.SagaInstance;
import com.study.ecommerce.ordersaga.domain.SagaState;

import java.util.Optional;
import java.util.UUID;

/**
 * PORT de persistência da saga + controle de idempotência.
 *
 * <p>A durabilidade do estado é o que diferencia uma saga ORQUESTRADA séria de um
 * "if/else perdido na memória": se o orquestrador reiniciar, o estado de cada
 * checkout sobrevive no Postgres.</p>
 */
public interface SagaRepository {

    Optional<SagaInstance> findByOrderId(String orderId);

    void insert(SagaInstance instance);

    void updateState(String orderId, SagaState state);

    /**
     * Registra uma mensagem como processada. Retorna {@code true} se foi a PRIMEIRA
     * vez (deve processar) ou {@code false} se já tinha sido vista (deve ignorar).
     * É a defesa de IDEMPOTÊNCIA contra a entrega at-least-once do Kafka.
     */
    boolean markProcessed(UUID messageId);
}
