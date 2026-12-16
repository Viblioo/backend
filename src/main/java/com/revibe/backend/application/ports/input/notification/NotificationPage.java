package com.revibe.backend.application.ports.input.notification;

import com.revibe.backend.application.ports.output.notification.NotificationCursor;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * @param next
 *            cursor de la página siguiente; null si no hay más
 */
public record NotificationPage(List<NotificationView> items, @Nullable
NotificationCursor next) {
}
