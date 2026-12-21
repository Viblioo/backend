package com.revibe.backend.infrastructure.adapters.output.redis;

import com.revibe.backend.application.ports.output.security.SessionDevice;
import com.revibe.backend.application.ports.output.security.SessionInfo;
import com.revibe.backend.application.ports.output.security.SessionPort;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

/**
 * Sesiones en Redis:
 * <ul>
 * <li>session:{sha256(token)} -> userId, con TTL de 30 días que se renueva en cada uso.</li>
 * <li>user-sessions:{userId} -> set con los sha256 de sus tokens, para poder cerrarlas todas.</li>
 * <li>session-meta:{sha256(token)} -> hash con dispositivo, IP, creada y último uso (lista de sesiones activas), con el
 * mismo TTL que la sesión.</li>
 * </ul>
 * El id público de una sesión son los 16 primeros caracteres de su hash: identifica la sesión sin servir para usarla.
 * Se guarda el hash y no el token: si alguien lee Redis no obtiene tokens válidos. El set puede tener hashes de
 * sesiones ya caducadas; no molestan (borrar una clave que no existe no hace nada) y se limpian al crear sesiones.
 */
@Component
@RequiredArgsConstructor
public class RedisSessionAdapter implements SessionPort {

    private static final Duration TTL = Duration.ofDays(30);
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String SESSION_PREFIX = "session:";
    private static final String USER_SESSIONS_PREFIX = "user-sessions:";
    private static final String META_PREFIX = "session-meta:";
    private static final int PUBLIC_ID_LENGTH = 16;

    /**
     * Lee el userId renovando el TTL de la sesión (GETEX) y renueva también el del índice del usuario: el índice tiene
     * que vivir al menos tanto como su sesión más reciente. Una sola ida y vuelta a Redis por petición.
     */
    private static final RedisScript<String> RESOLVE = new DefaultRedisScript<>("""
            local userId = redis.call('GETEX', KEYS[1], 'EX', ARGV[1])
            if userId then
              redis.call('EXPIRE', ARGV[2] .. userId, ARGV[1])
              if redis.call('EXISTS', KEYS[2]) == 1 then
                redis.call('HSET', KEYS[2], 'lastUsedAt', ARGV[3])
                redis.call('EXPIRE', KEYS[2], ARGV[1])
              end
            end
            return userId
            """, String.class);

    private final StringRedisTemplate redis;
    private final Clock clock;

    @Override
    public String create(UUID userId, SessionDevice device) {
        var bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        String hash = sha256Hex(token);
        String index = indexKey(userId);

        pruneExpired(index);
        redis.opsForValue().set(SESSION_PREFIX + hash, userId.toString(), TTL);
        String now = String.valueOf(clock.millis());
        Map<String, String> meta = new HashMap<>();
        meta.put("createdAt", now);
        meta.put("lastUsedAt", now);
        if (device.name() != null) {
            meta.put("device", device.name());
        }
        if (device.ip() != null) {
            meta.put("ip", device.ip());
        }
        redis.opsForHash().putAll(META_PREFIX + hash, meta);
        redis.expire(META_PREFIX + hash, TTL);
        redis.opsForSet().add(index, hash);
        redis.expire(index, TTL);
        return token;
    }

    @Override
    public Optional<UUID> resolve(String token) {
        String hash = sha256Hex(token);
        String userId = redis.execute(RESOLVE, List.of(SESSION_PREFIX + hash, META_PREFIX + hash),
                String.valueOf(TTL.toSeconds()), USER_SESSIONS_PREFIX, String.valueOf(clock.millis()));
        return Optional.ofNullable(userId).map(UUID::fromString);
    }

    @Override
    public void revoke(String token) {
        String hash = sha256Hex(token);
        String userId = redis.opsForValue().getAndDelete(SESSION_PREFIX + hash);
        redis.delete(META_PREFIX + hash);
        if (userId != null) {
            redis.opsForSet().remove(USER_SESSIONS_PREFIX + userId, hash);
        }
    }

    @Override
    public void revokeAll(UUID userId) {
        String index = indexKey(userId);
        Set<String> hashes = redis.opsForSet().members(index);
        if (hashes != null && !hashes.isEmpty()) {
            redis.delete(keysOf(hashes));
        }
        redis.delete(index);
    }

    @Override
    public void revokeOthers(UUID userId, String keepToken) {
        String keep = sha256Hex(keepToken);
        String index = indexKey(userId);
        Set<String> hashes = redis.opsForSet().members(index);
        if (hashes == null) {
            return;
        }
        List<String> others = new ArrayList<>();
        for (String hash : hashes) {
            if (!hash.equals(keep)) {
                others.add(hash);
            }
        }
        if (!others.isEmpty()) {
            redis.delete(keysOf(others));
            redis.opsForSet().remove(index, others.toArray());
        }
    }

    @Override
    public Duration ttl() {
        return TTL;
    }

    @Override
    public List<SessionInfo> list(UUID userId) {
        String index = indexKey(userId);
        pruneExpired(index);
        Set<String> hashes = redis.opsForSet().members(index);
        if (hashes == null) {
            return List.of();
        }
        List<SessionInfo> result = new ArrayList<>();
        for (String hash : hashes) {
            Map<Object, Object> meta = redis.opsForHash().entries(META_PREFIX + hash);
            result.add(new SessionInfo(publicId(hash), (String) meta.get("device"), (String) meta.get("ip"),
                    instant(meta.get("createdAt")), instant(meta.get("lastUsedAt"))));
        }
        result.sort(Comparator.comparing(SessionInfo::lastUsedAt, Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(SessionInfo::id));
        return result;
    }

    @Override
    public String idOf(String token) {
        return publicId(sha256Hex(token));
    }

    @Override
    public boolean revokeById(UUID userId, String sessionId) {
        if (sessionId == null || sessionId.length() != PUBLIC_ID_LENGTH) {
            return false;
        }
        String index = indexKey(userId);
        Set<String> hashes = redis.opsForSet().members(index);
        if (hashes == null) {
            return false;
        }
        for (String hash : hashes) {
            if (publicId(hash).equals(sessionId)) {
                boolean existed = Boolean.TRUE.equals(redis.delete(SESSION_PREFIX + hash));
                redis.delete(META_PREFIX + hash);
                redis.opsForSet().remove(index, hash);
                return existed;
            }
        }
        return false;
    }

    private static List<String> keysOf(Collection<String> hashes) {
        List<String> keys = new ArrayList<>();
        for (String hash : hashes) {
            keys.add(SESSION_PREFIX + hash);
            keys.add(META_PREFIX + hash);
        }
        return keys;
    }

    private static String publicId(String hash) {
        return hash.substring(0, PUBLIC_ID_LENGTH);
    }

    private static @Nullable Instant instant(@Nullable
    Object millis) {
        return millis == null ? null : Instant.ofEpochMilli(Long.parseLong(millis.toString()));
    }

    /** Quita del índice las sesiones que ya han caducado solas, para que el set no crezca sin fin. */
    private void pruneExpired(String index) {
        Set<String> hashes = redis.opsForSet().members(index);
        if (hashes == null || hashes.isEmpty()) {
            return;
        }
        List<String> expired = new ArrayList<>();
        for (String hash : hashes) {
            if (!Boolean.TRUE.equals(redis.hasKey(SESSION_PREFIX + hash))) {
                expired.add(hash);
            }
        }
        if (!expired.isEmpty()) {
            redis.delete(expired.stream().map(h -> META_PREFIX + h).toList());
            redis.opsForSet().remove(index, expired.toArray());
        }
    }

    private static String indexKey(UUID userId) {
        return USER_SESSIONS_PREFIX + userId;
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
