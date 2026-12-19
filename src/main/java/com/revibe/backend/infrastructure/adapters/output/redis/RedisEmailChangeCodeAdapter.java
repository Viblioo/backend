package com.revibe.backend.infrastructure.adapters.output.redis;

import com.revibe.backend.application.ports.output.auth.EmailChangeCodePort;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

/**
 * email-change:{userId} -> hash { code: sha256(código), email, attempts }, con TTL. Igual que la recuperación de
 * contraseña: un cambio pendiente por usuario y 5 intentos.
 */
@Component
@RequiredArgsConstructor
public class RedisEmailChangeCodeAdapter implements EmailChangeCodePort {

    static final Duration TTL = Duration.ofMinutes(15);
    static final int MAX_ATTEMPTS = 5;

    private static final SecureRandom RANDOM = new SecureRandom();

    private static final RedisScript<Long> CREATE = new DefaultRedisScript<>("""
            redis.call('DEL', KEYS[1])
            redis.call('HSET', KEYS[1], 'code', ARGV[1], 'email', ARGV[2], 'attempts', 0)
            redis.call('EXPIRE', KEYS[1], ARGV[3])
            return 1
            """, Long.class);

    /** Devuelve el email si el código es bueno (y borra la clave); si no, suma el intento. Todo atómico. */
    private static final RedisScript<String> VERIFY = new DefaultRedisScript<>("""
            local stored = redis.call('HGET', KEYS[1], 'code')
            if not stored then
              return false
            end
            if stored == ARGV[1] then
              local email = redis.call('HGET', KEYS[1], 'email')
              redis.call('DEL', KEYS[1])
              return email
            end
            local attempts = redis.call('HINCRBY', KEYS[1], 'attempts', 1)
            if attempts >= tonumber(ARGV[2]) then
              redis.call('DEL', KEYS[1])
            end
            return false
            """, String.class);

    private final StringRedisTemplate redis;

    @Override
    public String create(UUID userId, String newEmail) {
        String code = "%06d".formatted(RANDOM.nextInt(1_000_000));
        redis.execute(CREATE, List.of(key(userId)), sha256Hex(code), newEmail, String.valueOf(TTL.toSeconds()));
        return code;
    }

    @Override
    public Optional<String> verify(UUID userId, String code) {
        return Optional.ofNullable(
                redis.execute(VERIFY, List.of(key(userId)), sha256Hex(code), String.valueOf(MAX_ATTEMPTS)));
    }

    private static String key(UUID userId) {
        return "email-change:" + userId;
    }

    private static String sha256Hex(String s) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(d);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
