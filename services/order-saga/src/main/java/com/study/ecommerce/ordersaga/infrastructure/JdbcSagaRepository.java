package com.study.ecommerce.ordersaga.infrastructure;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.study.ecommerce.ordersaga.application.SagaRepository;
import com.study.ecommerce.ordersaga.domain.SagaInstance;
import com.study.ecommerce.ordersaga.domain.SagaPayload;
import com.study.ecommerce.ordersaga.domain.SagaState;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * ADAPTER: persiste a saga no schema {@code saga} do Postgres.
 *
 * <p>O payload (itens, valor, cliente) é guardado como JSONB — flexível para um
 * agregado de coordenação que não precisa de consultas relacionais sobre seus
 * campos internos.</p>
 */
@Component
public class JdbcSagaRepository implements SagaRepository {

    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;

    public JdbcSagaRepository(JdbcTemplate jdbc, ObjectMapper mapper) {
        this.jdbc = jdbc;
        this.mapper = mapper;
    }

    @Override
    public Optional<SagaInstance> findByOrderId(String orderId) {
        List<SagaInstance> result = jdbc.query(
                "SELECT saga_id, order_id, state, payload FROM saga.order_saga WHERE order_id = ?::uuid",
                (rs, rowNum) -> new SagaInstance(
                        rs.getString("saga_id"),
                        rs.getString("order_id"),
                        SagaState.valueOf(rs.getString("state")),
                        readPayload(rs.getString("payload"))),
                orderId);
        return result.stream().findFirst();
    }

    @Override
    public void insert(SagaInstance instance) {
        jdbc.update(
                "INSERT INTO saga.order_saga (saga_id, order_id, state, payload) " +
                "VALUES (?::uuid, ?::uuid, ?, ?::jsonb)",
                instance.sagaId(), instance.orderId(), instance.state().name(),
                writePayload(instance.payload()));
    }

    @Override
    public void updateState(String orderId, SagaState state) {
        jdbc.update(
                "UPDATE saga.order_saga SET state = ?, updated_at = now() WHERE order_id = ?::uuid",
                state.name(), orderId);
    }

    @Override
    public boolean markProcessed(UUID messageId) {
        // ON CONFLICT DO NOTHING: se a mensagem já existe, 0 linhas afetadas → já processada.
        int inserted = jdbc.update(
                "INSERT INTO saga.processed_message (message_id) VALUES (?::uuid) ON CONFLICT DO NOTHING",
                messageId.toString());
        return inserted > 0;
    }

    private String writePayload(SagaPayload payload) {
        try {
            return mapper.writeValueAsString(payload);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Falha ao serializar SagaPayload", e);
        }
    }

    private SagaPayload readPayload(String json) {
        try {
            return mapper.readValue(json, SagaPayload.class);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Falha ao desserializar SagaPayload", e);
        }
    }
}
