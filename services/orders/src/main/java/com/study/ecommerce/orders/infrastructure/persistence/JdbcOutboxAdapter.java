package com.study.ecommerce.orders.infrastructure.persistence;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.study.ecommerce.orders.application.port.out.OutboxPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * ADAPTER de saída: grava eventos de integração na tabela {@code orders.outbox}.
 *
 * <p>É chamado DENTRO da transação do caso de uso ({@code @Transactional}). Como usa
 * o mesmo {@link JdbcTemplate}/DataSource do event store, o INSERT do evento e o
 * INSERT na outbox fazem parte da MESMA transação: ou os dois commitam, ou nenhum.
 * Essa atomicidade é o que torna a publicação no Kafka confiável (vide
 * {@link com.study.ecommerce.orders.infrastructure.messaging.OutboxRelay}).</p>
 *
 * <p>Guardamos o nome COMPLETO da classe ({@code getName()}) para o relay reconstruir
 * o objeto e republicá-lo com o cabeçalho de tipo que os consumidores esperam.</p>
 */
@Component
public class JdbcOutboxAdapter implements OutboxPort {

    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;

    public JdbcOutboxAdapter(JdbcTemplate jdbc, ObjectMapper mapper) {
        this.jdbc = jdbc;
        this.mapper = mapper;
    }

    @Override
    public void enqueue(String topic, String key, Object integrationEvent) {
        try {
            String payload = mapper.writeValueAsString(integrationEvent);
            jdbc.update(
                    "INSERT INTO orders.outbox (aggregate_id, topic, event_type, payload) " +
                    "VALUES (?::uuid, ?, ?, ?::jsonb)",
                    key, topic, integrationEvent.getClass().getName(), payload);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Falha ao serializar evento de integração", e);
        }
    }
}
