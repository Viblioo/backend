package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import com.revibe.backend.application.ports.input.notification.NotificationPage;
import com.revibe.backend.application.ports.input.notification.NotificationView;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Una página de la actividad. */
public record NotificationListResponse(List<Item> items,
        @Schema(description = "Pásalo como cursor para la página siguiente; null si no hay más")
        String nextCursor) {

    public record Item(UUID id,
            @Schema(description = "follow, follow_request, follow_accepted, event_invite, event_join_request, "
                    + "event_join_accepted, photo_like, photo_comment, post_comment, comment_reply, mention, photo_tag o album_revealed")
            String type,
            @Schema(description = "La última persona que lo ha hecho; null si no es de nadie (album_revealed)")
            Actor actor,
            @Schema(description = "Cuántas personas son, contando a actor: con 4, \"ana y 3 más\"")
            int actorCount,
            @Schema(description = "user, event, photo, comment o post")
            String entityType,
            UUID entityId,
            @Schema(description = "Datos extra según el tipo: eventTitle, eventId, requestId, postId, threadId", example = "{\"eventTitle\": \"Rooftop\"}")
            Map<String, String> data,
            boolean read,
            Instant createdAt) {

        static Item from(NotificationView view) {
            var entry = view.entry();
            Actor actor = entry.actor() == null
                    ? null
                    : new Actor(entry.actor().id(), entry.actor().username(), view.actorAvatarUrl());
            return new Item(entry.id(), entry.type().key(), actor, entry.actorCount(), entry.entityType().key(),
                    entry.entityId(), entry.data(), entry.read(), entry.createdAt());
        }
    }

    public record Actor(UUID id, String username, String avatarUrl) {
    }

    public static NotificationListResponse from(NotificationPage page, @Nullable
    String nextCursor) {
        return new NotificationListResponse(page.items().stream().map(Item::from).toList(), nextCursor);
    }
}
