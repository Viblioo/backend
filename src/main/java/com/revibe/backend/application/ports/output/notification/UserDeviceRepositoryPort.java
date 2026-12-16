package com.revibe.backend.application.ports.output.notification;

import com.revibe.backend.application.ports.input.notification.RegisterDeviceCommand;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

/** Tabla user_devices. */
public interface UserDeviceRepositoryPort {

    /** Inserta el móvil o, si el token ya existe, lo actualiza y lo pasa a este usuario. */
    void upsert(RegisterDeviceCommand device, Instant now);

    void delete(UUID userId, String pushToken);

    /** Tokens de los móviles de esos usuarios, sin los de quien tiene desactivada la preferencia {@code prefKey}. */
    List<String> findPushTokens(Collection<UUID> userIds, String prefKey);

    /** Borra móviles cuyo token ya no vale. */
    void deleteTokens(Collection<String> pushTokens);

    void markFailed(Collection<String> pushTokens, Instant now);
}
