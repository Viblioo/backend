package com.revibe.backend.application.ports.output.notification;

import java.util.UUID;

/**
 * Resultado de guardar una notificación.
 *
 * @param actorCount
 *            personas distintas que hay ya en la fila
 * @param repeated
 *            la misma persona ya estaba en la notificación sin leer
 */
public record StoredNotification(UUID id, int actorCount, boolean repeated) {
}
