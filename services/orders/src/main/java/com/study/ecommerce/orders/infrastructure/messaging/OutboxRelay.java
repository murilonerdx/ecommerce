package com.study.ecommerce.orders.infrastructure.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * RELAY da Transactional Outbox: o "message relay" do padrão.
 *
 * <p>Faz polling das linhas ainda não publicadas, envia ao Kafka e marca como
 * publicadas. Roda fora da transação do caso de uso, de forma assíncrona.</p>
 *
 * <p><b>Garantia de entrega</b>: ao menos uma vez (at-least-once). Se o processo
 * cair APÓS o {@code send} e ANTES do UPDATE {@code published_at}, a mensagem será
 * reenviada no próximo ciclo. Por isso TODO consumidor deve ser IDEMPOTENTE.</p>
 *
 * <p><b>Ordem</b>: ao primeiro erro, paramos o lote ({@code return}) em vez de
 * pular a mensagem travada — preservando a ordem de publicação por agregado.</p>
 */
@Component
public class OutboxRelay {

    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);

    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;
    private final KafkaTemplate<String, Object> kafka;

    public OutboxRelay(JdbcTemplate jdbc, ObjectMapper mapper, KafkaTemplate<String, Object> kafka) {
        this.jdbc = jdbc;
        this.mapper = mapper;
        this.kafka = kafka;
    }

    @Scheduled(fixedDelayString = "${app.outbox.poll-ms:500}")
    public void publishPending() {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT id, aggregate_id, topic, event_type, payload " +
                "FROM orders.outbox WHERE published_at IS NULL ORDER BY id LIMIT 100");

        for (Map<String, Object> row : rows) {
            long id = ((Number) row.get("id")).longValue();
            String key = String.valueOf(row.get("aggregate_id"));
            String topic = (String) row.get("topic");
            String eventType = (String) row.get("event_type");
            String payload = String.valueOf(row.get("payload")); // jsonb → texto JSON

            try {
                Class<?> clazz = Class.forName(eventType);
                Object event = mapper.readValue(payload, clazz);

                // .get() bloqueia até o broker ACKar: só marcamos publicado após confirmar.
                kafka.send(topic, key, event).get();

                jdbc.update("UPDATE orders.outbox SET published_at = now() WHERE id = ?", id);
                log.debug("Outbox publicada id={} type={} key={}", id, eventType, key);
            } catch (Exception e) {
                log.error("Falha ao publicar outbox id={} ({}); tentará novamente.", id, eventType, e);
                // Não marca como publicada e interrompe o lote para preservar ordem.
                return;
            }
        }
    }
}
