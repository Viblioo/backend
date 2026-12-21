package com.revibe.backend.application.ports.input.user;

import com.revibe.backend.domain.model.UserSettings;

/**
 * Ajustes más el estado de la 2FA, que vive en otra tabla y no se cambia desde aquí.
 */
public record UserSettingsView(UserSettings settings, boolean twoFactorEnabled) {
}
