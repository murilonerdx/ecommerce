package com.study.ecommerce.inventory;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.UUID;

/**
 * Guarda de idempotência (ver explicação detalhada no serviço payments).
 * {@code SET key 1 NX EX 24h}: só a primeira ocorrência da mensagem é processada.
 */
@Component
public class RedisIdempotency {

    private final StringRedisTemplate redis;

    public RedisIdempotency(StringRedisTemplate redis) {
        this.redis = redis;
    }

    public boolean firstTime(String scope, UUID messageId) {
        Boolean acquired = redis.opsForValue()
                .setIfAbsent(scope + ":" + messageId, "1", Duration.ofHours(24));
        return Boolean.TRUE.equals(acquired);
    }
}
