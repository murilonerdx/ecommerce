package com.study.ecommerce.shipping;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.UUID;

/** Guarda de idempotência (ver explicação no serviço payments). */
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
