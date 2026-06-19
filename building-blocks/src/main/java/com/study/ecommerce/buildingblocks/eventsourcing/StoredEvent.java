package com.study.ecommerce.buildingblocks.eventsourcing;

import java.time.Instant;

/**
 * Forma SERIALIZADA de um evento no event store — o que de fato vai para a tabela
 * {@code orders.event_store}.
 *
 * <p>Repare que o payload é {@code String} (JSON): o building-blocks não conhece
 * Jackson nem o formato concreto. A tradução entre {@code DomainEvent} (objeto rico
 * do domínio) e {@code StoredEvent} (linha serializada) é responsabilidade de um
 * {@link EventSerializer}, que vive na camada de infraestrutura. Assim o domínio
 * permanece independente de tecnologia de serialização.</p>
 *
 * @param aggregateId   identidade do agregado dono do stream
 * @param aggregateType nome lógico do tipo (ex.: "Order") — útil para projeções
 * @param sequenceNo    posição no stream (1,2,3...) = versão do agregado
 * @param eventType     nome do evento (ex.: "OrderPlaced") — usado para desserializar
 * @param payloadJson   corpo do evento serializado
 * @param metadataJson  metadados (traceId, causationId, userId...) serializados
 * @param occurredAt    quando o fato ocorreu
 */
public record StoredEvent(
        String aggregateId,
        String aggregateType,
        long sequenceNo,
        String eventType,
        String payloadJson,
        String metadataJson,
        Instant occurredAt) {
}
