package com.study.ecommerce.orders.infrastructure.persistence;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.study.ecommerce.orders.application.port.out.OrderReadModel;
import com.study.ecommerce.orders.application.query.OrderView;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * ADAPTER de saída: o READ MODEL (projeção CQRS) guardado no Redis.
 *
 * <p>Guarda cada pedido como JSON na chave {@code order:<id>}. Leituras O(1), de
 * baixíssima latência — o objetivo do query side. É populado de forma assíncrona
 * pela projeção que consome os eventos (logo, eventualmente consistente).</p>
 *
 * <p>Por ser um cache/projeção, pode ser RECONSTRUÍDO a qualquer momento relendo o
 * event store: a fonte da verdade nunca é o Redis. Isso é libertador — se a
 * projeção tiver um bug, você corrige o código e reprojeta do zero.</p>
 */
@Component
public class RedisOrderReadModel implements OrderReadModel {

    private static final String KEY_PREFIX = "order:";

    private final StringRedisTemplate redis;
    private final ObjectMapper mapper;

    public RedisOrderReadModel(StringRedisTemplate redis, ObjectMapper mapper) {
        this.redis = redis;
        this.mapper = mapper;
    }

    @Override
    public void save(OrderView view) {
        try {
            redis.opsForValue().set(KEY_PREFIX + view.orderId(), mapper.writeValueAsString(view));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Falha ao serializar OrderView", e);
        }
    }

    @Override
    public Optional<OrderView> findById(String orderId) {
        String json = redis.opsForValue().get(KEY_PREFIX + orderId);
        if (json == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(mapper.readValue(json, OrderView.class));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Falha ao desserializar OrderView", e);
        }
    }
}
