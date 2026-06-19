package com.study.ecommerce.orders.infrastructure.persistence;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.study.ecommerce.buildingblocks.ddd.DomainEvent;
import com.study.ecommerce.buildingblocks.eventsourcing.EventSerializer;
import com.study.ecommerce.buildingblocks.eventsourcing.StoredEvent;
import com.study.ecommerce.orders.domain.event.OrderCancelledEvent;
import com.study.ecommerce.orders.domain.event.OrderConfirmedEvent;
import com.study.ecommerce.orders.domain.event.OrderPlacedEvent;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * ADAPTER de serialização: traduz {@link DomainEvent} ⇄ {@link StoredEvent} usando
 * Jackson (JSON). Mantém um REGISTRO {@code eventType → classe} para resolver a
 * desserialização.
 *
 * <p>O {@code eventType} gravado é o nome simples da classe (ex.: "OrderPlacedEvent").
 * Em produção, prefira um nome lógico estável e versionado (ex.: "order.placed.v1"),
 * para poder evoluir o esquema sem amarrar ao nome da classe Java.</p>
 */
@Component
public class OrderEventSerializer implements EventSerializer {

    private final ObjectMapper mapper;
    private final Map<String, Class<? extends DomainEvent>> registry;

    public OrderEventSerializer(ObjectMapper mapper) {
        this.mapper = mapper;
        this.registry = Map.of(
                OrderPlacedEvent.class.getSimpleName(), OrderPlacedEvent.class,
                OrderConfirmedEvent.class.getSimpleName(), OrderConfirmedEvent.class,
                OrderCancelledEvent.class.getSimpleName(), OrderCancelledEvent.class);
    }

    @Override
    public StoredEvent serialize(String aggregateId, String aggregateType, long sequenceNo, DomainEvent event) {
        try {
            String payload = mapper.writeValueAsString(event);
            return new StoredEvent(
                    aggregateId,
                    aggregateType,
                    sequenceNo,
                    event.getClass().getSimpleName(),
                    payload,
                    "{}",
                    event.occurredAt());
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Falha ao serializar evento de domínio", e);
        }
    }

    @Override
    public DomainEvent deserialize(StoredEvent stored) {
        Class<? extends DomainEvent> type = registry.get(stored.eventType());
        if (type == null) {
            throw new IllegalStateException("Tipo de evento desconhecido: " + stored.eventType());
        }
        try {
            return mapper.readValue(stored.payloadJson(), type);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Falha ao desserializar evento " + stored.eventType(), e);
        }
    }
}
