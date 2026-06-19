package com.study.ecommerce.payments;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.UUID;

/**
 * Guarda de IDEMPOTÊNCIA baseada em Redis.
 *
 * <p>O Kafka entrega "ao menos uma vez": a mesma mensagem pode reaparecer após um
 * rebalance ou um reprocessamento. Sem proteção, cobraríamos o cliente duas vezes.
 * Usamos {@code SET key value NX EX 24h} (atômico): a PRIMEIRA gravação vence;
 * qualquer repetição encontra a chave e é descartada.</p>
 */
@Component
public class RedisIdempotency {

    private final StringRedisTemplate redis;

    public RedisIdempotency(StringRedisTemplate redis) {
        this.redis = redis;
    }

    /** {@code true} se é a primeira vez que vemos esta mensagem (deve processar). */
    public boolean firstTime(String scope, UUID messageId) {
        Boolean acquired = redis.opsForValue()
                .setIfAbsent(scope + ":" + messageId, "1", Duration.ofHours(24));
        return Boolean.TRUE.equals(acquired);
    }
}
