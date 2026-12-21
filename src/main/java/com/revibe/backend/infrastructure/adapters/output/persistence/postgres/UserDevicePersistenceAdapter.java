package com.revibe.backend.infrastructure.adapters.output.persistence.postgres;

import com.revibe.backend.application.ports.input.notification.RegisterDeviceCommand;
import com.revibe.backend.application.ports.output.notification.UserDeviceRepositoryPort;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** Tabla user_devices con SQL a mano: el registro es un upsert por push_token. */
@Component
@RequiredArgsConstructor
public class UserDevicePersistenceAdapter implements UserDeviceRepositoryPort {

    private static final String UPSERT = """
            INSERT INTO user_devices (user_id, platform, device_name, app_version, push_token, created_at, last_seen_at)
            VALUES (:userId, :platform, :deviceName, :appVersion, :pushToken, :now, :now)
            ON CONFLICT (push_token) DO UPDATE
               SET user_id = EXCLUDED.user_id, platform = EXCLUDED.platform, device_name = EXCLUDED.device_name,
                   app_version = EXCLUDED.app_version, last_seen_at = EXCLUDED.last_seen_at, last_error_at = NULL
            """;

    /** Una preferencia que no aparece está activada (ver UserSettings). */
    private static final String FIND_TOKENS = """
            SELECT d.push_token
              FROM user_devices d
              LEFT JOIN user_settings s ON s.user_id = d.user_id
             WHERE d.user_id IN (:userIds)
               AND d.push_token IS NOT NULL
               AND COALESCE(CAST(s.notif_prefs ->> :prefKey AS boolean), true)
            """;

    private final JdbcClient jdbc;

    @Override
    public void upsert(RegisterDeviceCommand device, Instant now) {
        jdbc.sql(UPSERT)
                .param("userId", device.userId())
                .param("platform", device.platform().key())
                .param("deviceName", device.deviceName())
                .param("appVersion", device.appVersion())
                .param("pushToken", device.pushToken())
                .param("now", utc(now))
                .update();
    }

    @Override
    public void delete(UUID userId, String pushToken) {
        jdbc.sql("DELETE FROM user_devices WHERE user_id = :userId AND push_token = :pushToken")
                .param("userId", userId)
                .param("pushToken", pushToken)
                .update();
    }

    @Override
    public List<String> findPushTokens(Collection<UUID> userIds, String prefKey) {
        if (userIds.isEmpty()) {
            return List.of();
        }
        return jdbc.sql(FIND_TOKENS)
                .param("userIds", userIds)
                .param("prefKey", prefKey)
                .query(String.class)
                .list();
    }

    @Override
    public void deleteTokens(Collection<String> pushTokens) {
        jdbc.sql("DELETE FROM user_devices WHERE push_token IN (:tokens)").param("tokens", pushTokens).update();
    }

    @Override
    public void markFailed(Collection<String> pushTokens, Instant now) {
        jdbc.sql("UPDATE user_devices SET last_error_at = :now WHERE push_token IN (:tokens)")
                .param("now", utc(now))
                .param("tokens", pushTokens)
                .update();
    }

    private static OffsetDateTime utc(Instant instant) {
        return OffsetDateTime.ofInstant(instant, ZoneOffset.UTC);
    }
}
