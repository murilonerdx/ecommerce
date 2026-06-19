package com.study.ecommerce.buildingblocks.eventsourcing;

import com.study.ecommerce.buildingblocks.ddd.DomainEvent;

/**
 * PORT de serialização entre o evento rico do domínio ({@link DomainEvent}) e a
 * sua forma persistida ({@link StoredEvent}).
 *
 * <p>Existe para manter o domínio agnóstico de JSON/Avro/Protobuf. O adapter
 * concreto (em orders/infrastructure) usa Jackson e um registro de tipos
 * {@code eventType -> Class} para resolver a desserialização.</p>
 *
 * <p>Ponto sutil de produção: ao desserializar você lida com <b>versionamento de
 * esquema</b> de eventos antigos (upcasting). Eventos são imutáveis e vivem para
 * sempre, então o formato precisa evoluir com cuidado.</p>
 */
public interface EventSerializer {

    /** Converte um evento de domínio em sua linha persistível, com a posição no stream. */
    StoredEvent serialize(String aggregateId,
                          String aggregateType,
                          long sequenceNo,
                          DomainEvent event);

    /** Reconstrói o evento de domínio a partir da linha persistida. */
    DomainEvent deserialize(StoredEvent stored);
}
