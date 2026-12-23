package com.revibe.backend.application.service.post;

import com.revibe.backend.application.event.NotificationRequest;
import com.revibe.backend.application.ports.output.user.UserQueryPort;
import com.revibe.backend.domain.model.Mentions;
import com.revibe.backend.domain.model.NotificationEntityType;
import com.revibe.backend.domain.model.NotificationType;
import com.revibe.backend.domain.model.Post;
import com.revibe.backend.domain.model.PostComment;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Component;

/**
 * Avisos de un comentario nuevo: a quien responde, a quien menciona y al autor de la publicación. Cada persona recibe
 * uno como mucho, el más concreto. Solo a quien puede ver la publicación; los bloqueos con quien comenta y las
 * preferencias se miran al entregarlo.
 */
@Component
@RequiredArgsConstructor
class CommentNotifier {

    private final PostAccess access;
    private final UserQueryPort userQuery;
    private final ApplicationEventPublisher events;

    /**
     * @param repliedTo
     *            el comentario al que responde; null si comenta la publicación
     */
    void commented(Post post, PostComment comment, @Nullable
    PostComment repliedTo) {
        Set<UUID> notified = new HashSet<>();
        notified.add(comment.getAuthorId()); // nunca a uno mismo
        if (repliedTo != null) {
            // Por el comentario al que se responde: varias respuestas sin leer se juntan en un aviso
            send(notified, post, comment, NotificationType.COMMENT_REPLY, repliedTo.getAuthorId(),
                    NotificationEntityType.COMMENT, repliedTo.getId());
        }
        Set<String> mentioned = Mentions.in(comment.getBody());
        if (!mentioned.isEmpty()) {
            userQuery.findActiveByUsernames(mentioned)
                    .forEach(user -> send(notified, post, comment, NotificationType.MENTION, user.id(),
                            NotificationEntityType.COMMENT, comment.getId()));
        }
        send(notified, post, comment, NotificationType.POST_COMMENT, post.getAuthorId(), NotificationEntityType.POST,
                post.getId());
    }

    private void send(Set<UUID> notified, Post post, PostComment comment, NotificationType type, UUID to,
            NotificationEntityType entityType, UUID entityId) {
        if (!notified.add(to) || !access.canView(post, to)) {
            return;
        }
        events.publishEvent(NotificationRequest.of(type, to, comment.getAuthorId(), entityType, entityId)
                .with(NotificationRequest.DATA_POST_ID, post.getId().toString())
                .with(NotificationRequest.DATA_THREAD_ID, comment.threadId().toString()));
    }
}
