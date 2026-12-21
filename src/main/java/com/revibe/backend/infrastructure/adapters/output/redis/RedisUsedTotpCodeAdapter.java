package com.revibe.backend.infrastructure.adapters.output.redis;

import com.revibe.backend.application.ports.output.security.UsedTotpCodePort;
import java.time.Duration;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/**
 * totp-used:{userId}:{intervalo} -> "1". SET NX: atómico, así dos peticiones a la vez con el mismo código no pasan las
 * dos. El TTL cubre el tiempo en que el código sigue siendo aceptado (su intervalo y el margen de desfase).
 */
@Component
@RequiredArgsConstructor
public class RedisUsedTotpCodeAdapter implements UsedTotpCodePort {

    static final Duration TTL = Duration.ofMinutes(2);

    private final StringRedisTemplate redis;

    @Override
    public boolean markUsed(UUID userId, long timeStep) {
        return Boolean.TRUE.equals(redis.opsForValue().setIfAbsent("totp-used:" + userId + ":" + timeStep, "1", TTL));
    }
}
