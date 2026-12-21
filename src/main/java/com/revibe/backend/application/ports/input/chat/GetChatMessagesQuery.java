package com.revibe.backend.application.ports.input.chat;

import java.util.UUID;

/**
 * Leer el chat de un evento con paginación por cursor (el id del mensaje, que es un UUIDv7 y ordena por tiempo).
 * <ul>
 * <li>Sin before ni after: los últimos mensajes.</li>
 * <li>before: los anteriores a ese mensaje (cargar historial hacia arriba).</li>
 * <li>after: los posteriores a ese mensaje (ponerse al día al reconectar).</li>
 * </ul>
 * before y after no pueden venir a la vez. limit null usa el tamaño por defecto.
 */
public record GetChatMessagesQuery(UUID eventId, UUID userId, UUID before, UUID after, Integer limit) {
}
