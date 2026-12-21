package com.revibe.backend.application.ports.output.user;

import com.revibe.backend.domain.model.UserSettings;
import java.util.Optional;
import java.util.UUID;

/** Tabla user_settings. */
public interface UserSettingsRepositoryPort {

    Optional<UserSettings> findByUserId(UUID userId);

    /** Inserta o sustituye la fila del usuario. */
    void save(UserSettings settings);
}
