package com.revibe.backend.application.ports.input.user;

import java.util.Map;
import java.util.UUID;

/**
 * @param language
 *            null = no cambiar
 * @param notificationPrefs
 *            null = no cambiar; si viene, solo cambian los tipos que trae (el resto se quedan como estaban)
 */
public record UpdateSettingsCommand(UUID userId, String language, Map<String, Boolean> notificationPrefs) {
}
