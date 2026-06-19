package com.study.ecommerce.orders.infrastructure.persistence;

import com.study.ecommerce.buildingblocks.eventsourcing.ConcurrencyConflictException;
import com.study.ecommerce.buildingblocks.eventsourcing.EventStore;
import com.study.ecommerce.buildingblocks.eventsourcing.StoredEvent;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.BatchPreparedStatementSetter;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.List;

/**
 * ADAPTER de saída: implementa o {@link EventStore} sobre PostgreSQL com JDBC puro.
 *
 * <p>Usar JDBC (e não um ORM) aqui é proposital: você VÊ o SQL e entende que um
 * event store é, na essência, uma tabela <b>append-only</b>. Nada de UPDATE/DELETE.</p>
 *
 * <p><b>Concorrência otimista</b> em duas camadas de defesa:</p>
 * <ol>
 *   <li>Checagem explícita {@code MAX(sequence_no) == expectedVersion} → erro limpo.</li>
 *   <li>A PK {@code (aggregate_id, sequence_no)}: se dois writers passarem pela
 *       checagem simultaneamente, um colide na PK e recebe {@link DuplicateKeyException},
 *       que traduzimos em {@link ConcurrencyConflictException}. A PK é a garantia
 *       FORTE; a checagem é só para uma mensagem de erro antecipada.</li>
 * </ol>
 */
@Component
public class PostgresEventStore implements EventStore {

    private final JdbcTemplate jdbc;

    public PostgresEventStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void appendToStream(String aggregateId,
                               String aggregateType,
                               long expectedVersion,
                               List<StoredEvent> newEvents) {
        if (newEvents.isEmpty()) {
            return;
        }

        Long current = jdbc.queryForObject(
                "SELECT COALESCE(MAX(sequence_no), 0) FROM orders.event_store WHERE aggregate_id = ?::uuid",
                Long.class, aggregateId);
        long currentVersion = (current == null) ? 0L : current;
        if (currentVersion != expectedVersion) {
            throw new ConcurrencyConflictException(aggregateId, expectedVersion);
        }

        try {
            jdbc.batchUpdate(
                    "INSERT INTO orders.event_store " +
                    "(aggregate_id, aggregate_type, sequence_no, event_type, payload, metadata, occurred_at) " +
                    "VALUES (?::uuid, ?, ?, ?, ?::jsonb, ?::jsonb, ?)",
                    new BatchPreparedStatementSetter() {
                        @Override
                        public void setValues(PreparedStatement ps, int i) throws SQLException {
                            StoredEvent e = newEvents.get(i);
                            ps.setString(1, e.aggregateId());
                            ps.setString(2, e.aggregateType());
                            ps.setLong(3, e.sequenceNo());
                            ps.setString(4, e.eventType());
                            ps.setString(5, e.payloadJson());
                            ps.setString(6, e.metadataJson());
                            ps.setTimestamp(7, Timestamp.from(e.occurredAt()));
                        }

                        @Override
                        public int getBatchSize() {
                            return newEvents.size();
                        }
                    });
        } catch (DuplicateKeyException ex) {
            // Corrida perdida na PK: outro writer commitou a mesma versão primeiro.
            throw new ConcurrencyConflictException(aggregateId, expectedVersion);
        }
    }

    @Override
    public List<StoredEvent> readStream(String aggregateId) {
        return jdbc.query(
                "SELECT aggregate_id, aggregate_type, sequence_no, event_type, payload, metadata, occurred_at " +
                "FROM orders.event_store WHERE aggregate_id = ?::uuid ORDER BY sequence_no",
                (rs, rowNum) -> new StoredEvent(
                        rs.getString("aggregate_id"),
                        rs.getString("aggregate_type"),
                        rs.getLong("sequence_no"),
                        rs.getString("event_type"),
                        rs.getString("payload"),
                        rs.getString("metadata"),
                        rs.getTimestamp("occurred_at").toInstant()),
                aggregateId);
    }
}
