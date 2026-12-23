package com.revibe.backend.application.service.post;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.revibe.backend.application.event.NotificationRequest;
import com.revibe.backend.application.ports.output.user.PublicUser;
import com.revibe.backend.application.ports.output.user.UserQueryPort;
import com.revibe.backend.domain.model.NotificationType;
import com.revibe.backend.domain.model.Post;
import com.revibe.backend.domain.model.PostComment;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

@ExtendWith(MockitoExtension.class)
class CommentNotifierTest {

    private static final Instant NOW = Instant.parse("2026-12-16T12:00:00Z");

    private final UUID owner = UUID.randomUUID();
    private final UUID ana = UUID.randomUUID();
    private final UUID luis = UUID.randomUUID();
    private final UUID me = UUID.randomUUID();
    private final UUID photo = UUID.randomUUID();
    private final Post post = new Post(UUID.randomUUID(), owner, UUID.randomUUID(), "Cena", null, "Madrid",
            BigDecimal.ONE, BigDecimal.ONE, List.of(photo), photo, NOW, NOW);

    @Mock
    private PostAccess access;
    @Mock
    private UserQueryPort userQuery;
    @Mock
    private ApplicationEventPublisher events;

    private CommentNotifier notifier;

    @BeforeEach
    void setUp() {
        notifier = new CommentNotifier(access, userQuery, events);
        lenient().when(access.canView(any(), any())).thenReturn(true);
    }

    @Test
    void aCommentReachesThePostAuthor() {
        PostComment comment = comment(me, null, "Hola");

        notifier.commented(post, comment, null);

        NotificationRequest sent = sent().getFirst();
        assertThat(sent.type()).isEqualTo(NotificationType.POST_COMMENT);
        assertThat(sent.toUserId()).isEqualTo(owner);
        assertThat(sent.fromUserId()).isEqualTo(me);
        assertThat(sent.entityId()).isEqualTo(post.getId());
        assertThat(sent.data()).isEqualTo(
                Map.of("postId", post.getId().toString(), "threadId", comment.getId().toString()));
    }

    @Test
    void everyoneGetsOnlyTheMostSpecificOne() {
        PostComment root = comment(ana, null, "Hola");
        PostComment reply = comment(me, root.getId(), "@ana @luis @owner @me"); // "me" es demasiado corto para ser un username
        when(userQuery.findActiveByUsernames(Set.of("ana", "luis", "owner")))
                .thenReturn(List.of(user(ana), user(luis), user(owner)));

        notifier.commented(post, reply, root);

        assertThat(sent().stream().collect(Collectors.toMap(NotificationRequest::toUserId, NotificationRequest::type)))
                .isEqualTo(Map.of(ana, NotificationType.COMMENT_REPLY, luis, NotificationType.MENTION, owner,
                        NotificationType.MENTION));
        assertThat(sent()).allSatisfy(
                request -> assertThat(request.data()).containsEntry("threadId", root.getId().toString()));
    }

    @Test
    void notToWhoCannotSeeThePost() {
        when(access.canView(post, luis)).thenReturn(false);
        when(userQuery.findActiveByUsernames(Set.of("luis"))).thenReturn(List.of(user(luis)));

        notifier.commented(post, comment(me, null, "@luis"), null);

        assertThat(sent()).extracting(NotificationRequest::toUserId).containsExactly(owner);
    }

    @Test
    void neverToMyself() {
        notifier.commented(post, comment(owner, null, "Gracias"), null);

        verifyNoInteractions(events);
    }

    private List<NotificationRequest> sent() {
        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(events, atLeast(1)).publishEvent(captor.capture());
        return captor.getAllValues().stream().map(NotificationRequest.class::cast).toList();
    }

    private PostComment comment(UUID author, UUID parent, String body) {
        return new PostComment(UUID.randomUUID(), post.getId(), author, parent, body, NOW);
    }

    private static PublicUser user(UUID id) {
        return new PublicUser(id, "u" + id, "Test", null, null, null, false);
    }
}
