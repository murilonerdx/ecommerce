package com.study.ecommerce.buildingblocks.eventsourcing;

import java.util.List;

/**
 * PORT (interface de saída, na linguagem da Arq. Hexagonal) do EVENT STORE.
 *
 * <p>O domínio/aplicação dependem desta abstração; o ADAPTER concreto
 * (Postgres via JDBC, EventStoreDB, etc.) implementa-a na infraestrutura. Trocar
 * a tecnologia de persistência é trocar o adapter — nada no domínio muda.</p>
 *
 * <p>Um event store é um banco <b>append-only</b>: eventos nunca são alterados nem
 * apagados. O estado atual é sempre derivado relendo o stream.</p>
 */
public interface EventStore {

    /**
     * Acrescenta eventos ao stream de um agregado, com CONCORRÊNCIA OTIMISTA.
     *
     * @param aggregateId     stream alvo
     * @param aggregateType   tipo lógico do agregado
     * @param expectedVersion versão que o chamador LEU. Se o stream já avançou além
     *                        disso (outro escritor commitou antes), a implementação
     *                        DEVE lançar {@link ConcurrencyConflictException}.
     * @param newEvents       eventos a anexar, já com sequence_no = expectedVersion+1...
     */
    void appendToStream(String aggregateId,
                        String aggregateType,
                        long expectedVersion,
                        List<StoredEvent> newEvents);

    /**
     * Lê o stream completo de um agregado, em ordem de {@code sequenceNo}.
     * Lista vazia significa "agregado inexistente".
     */
    List<StoredEvent> readStream(String aggregateId);
}
