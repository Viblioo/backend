package com.revibe.backend.infrastructure.adapters.output.redis;

import com.revibe.backend.application.ports.output.security.LoginChallengePort;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/**
 * login-2fa:{sha256(token)} -> userId, con TTL corto. Como en las sesiones, se guarda el hash y no el token.
 */
@Component
@RequiredArgsConstructor
public class RedisLoginChallengeAdapter implements LoginChallengePort {

    static final Duration TTL = Duration.ofMinutes(5);
    private static final String PREFIX = "login-2fa:";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final StringRedisTemplate redis;

    @Override
    public String create(UUID userId) {
        var bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        redis.opsForValue().set(key(token), userId.toString(), TTL);
        return token;
    }

    @Override
    public Optional<UUID> find(String token) {
        return Optional.ofNullable(redis.opsForValue().get(key(token))).map(UUID::fromString);
    }

    @Override
    public void delete(String token) {
        redis.delete(key(token));
    }

    @Override
    public Duration ttl() {
        return TTL;
    }

    private static String key(String token) {
        return PREFIX + sha256Hex(token);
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
