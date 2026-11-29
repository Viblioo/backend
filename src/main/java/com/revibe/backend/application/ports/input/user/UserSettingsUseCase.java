package com.revibe.backend.application.ports.input.user;

import java.util.UUID;

public interface UserSettingsUseCase {

    /** Ajustes del usuario; los valores por defecto si nunca los ha cambiado. */
    UserSettingsView get(UUID userId);

    /** Cambia solo los campos que vienen (no null) y devuelve cómo quedan. */
    UserSettingsView update(UpdateSettingsCommand command);
}
