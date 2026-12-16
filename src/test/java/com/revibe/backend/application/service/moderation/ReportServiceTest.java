package com.revibe.backend.application.service.moderation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.revibe.backend.application.ports.input.event.GetEventUseCase;
import com.revibe.backend.application.ports.input.moderation.ReportCommand;
import com.revibe.backend.application.ports.input.moderation.ReportResult;
import com.revibe.backend.application.ports.output.event.EventParticipantRepositoryPort;
import com.revibe.backend.application.ports.output.moderation.ReportRepositoryPort;
import com.revibe.backend.application.ports.output.moderation.ReportTarget;
import com.revibe.backend.application.ports.output.moderation.ReportTargetQueryPort;
import com.revibe.backend.application.ports.output.post.PostCommentRepositoryPort;
import com.revibe.backend.application.ports.output.security.RateLimit;
import com.revibe.backend.application.ports.output.security.RateLimiterPort;
import com.revibe.backend.application.ports.output.social.Relationship;
import com.revibe.backend.application.ports.output.social.SocialGraphPort;
import com.revibe.backend.application.ports.output.user.PublicUser;
import com.revibe.backend.application.ports.output.user.UserQueryPort;
import com.revibe.backend.application.service.post.PostAccess;
import com.revibe.backend.domain.exception.CannotReportOwnContentException;
import com.revibe.backend.domain.exception.EventNotFoundException;
import com.revibe.backend.domain.exception.PostNotFoundException;
import com.revibe.backend.domain.exception.ReportTargetNotFoundException;
import com.revibe.backend.domain.exception.TooManyRequestsException;
import com.revibe.backend.domain.model.ParticipantStatus;
import com.revibe.backend.domain.model.Post;
import com.revibe.backend.domain.model.PostComment;
import com.revibe.backend.domain.model.ReportReason;
import com.revibe.backend.domain.model.ReportTargetType;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ReportServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-01T10:00:00Z");

    private final UUID me = UUID.randomUUID();
    private final UUID author = UUID.randomUUID();
    private final UUID target = UUID.randomUUID();
    private final UUID event = UUID.randomUUID();

    @Mock
    private ReportRepositoryPort reports;
    @Mock
    private ReportTargetQueryPort targets;
    @Mock
    private GetEventUseCase getEvent;
    @Mock
    private PostAccess postAccess;
    @Mock
    private PostCommentRepositoryPort postComments;
    @Mock
    private EventParticipantRepositoryPort participants;
    @Mock
    private SocialGraphPort graph;
    @Mock
    private UserQueryPort users;
    @Mock
    private RateLimiterPort limiter;

    private ReportService service;

    @BeforeEach
    void setUp() {
        service = new ReportService(reports, targets, getEvent, postAccess, postComments, participants, graph,
                users, limiter, Clock.fixed(NOW, ZoneOffset.UTC));
        lenient().when(limiter.tryAcquire(any(), any())).thenReturn(Optional.empty());
        lenient().when(participants.findStatus(any(), any())).thenReturn(Optional.empty());
    }

    @Test
    void overTheLimitNothingIsLookedUp() {
        when(limiter.tryAcquire(RateLimit.REPORTS_PER_USER, me.toString()))
                .thenReturn(Optional.of(Duration.ofMinutes(3)));

        assertThatThrownBy(() -> report(ReportTargetType.USER, target)).isInstanceOf(TooManyRequestsException.class);
        verifyNoInteractions(users, reports);
    }

    @Test
    void reportsAUserUnlessTheyBlockedMe() {
        givenUser(target, false);
        givenRelationship(target, false, true, false); // le he bloqueado yo: se puede
        var saved = new ReportResult(UUID.randomUUID(), NOW, true);
        when(reports.saveOrGetOpen(any(), any())).thenReturn(saved);

        assertThat(report(ReportTargetType.USER, target)).isSameAs(saved);
        verify(reports).saveOrGetOpen(command(ReportTargetType.USER, target), NOW);

        givenRelationship(target, false, false, true);
        assertNotFound(ReportTargetType.USER);
    }

    @Test
    void cannotReportMyselfNorMyOwnThings() {
        givenUser(me, false);
        assertThatThrownBy(() -> report(ReportTargetType.USER, me))
                .isInstanceOf(CannotReportOwnContentException.class);

        givenPost(target, me);
        assertThatThrownBy(() -> report(ReportTargetType.POST, target))
                .isInstanceOf(CannotReportOwnContentException.class);
        verifyNoInteractions(reports);
    }

    @Test
    void anEventIHaveNoAccessToIsNotFound() {
        when(getEvent.get(any())).thenThrow(new EventNotFoundException());

        assertNotFound(ReportTargetType.EVENT);
    }

    @Test
    void photosAreOnlyForAcceptedParticipants() {
        when(targets.findPhoto(target)).thenReturn(Optional.of(new ReportTarget(author, event, null)));
        when(participants.findStatus(event, me)).thenReturn(Optional.of(ParticipantStatus.INVITED));

        assertNotFound(ReportTargetType.PHOTO);

        when(participants.findStatus(event, me)).thenReturn(Optional.of(ParticipantStatus.ACCEPTED));
        report(ReportTargetType.PHOTO, target);
        verify(reports).saveOrGetOpen(command(ReportTargetType.PHOTO, target), NOW);
    }

    @Test
    void aPhotoCommentNeedsTheAlbumAndAnEventCommentNeedsTheEvent() {
        when(targets.findComment(target)).thenReturn(Optional.of(new ReportTarget(author, event, UUID.randomUUID())));
        assertNotFound(ReportTargetType.COMMENT);
        verifyNoInteractions(getEvent);

        when(targets.findComment(target)).thenReturn(Optional.of(new ReportTarget(author, event, null)));
        when(getEvent.get(any())).thenThrow(new EventNotFoundException());
        assertNotFound(ReportTargetType.COMMENT);
    }

    @Test
    void aPostIsReportableIfItCanBeOpened() {
        givenPost(target, author);
        report(ReportTargetType.POST, target);
        verify(reports).saveOrGetOpen(command(ReportTargetType.POST, target), NOW);

        when(postAccess.requireVisible(target, me)).thenThrow(new PostNotFoundException());
        assertNotFound(ReportTargetType.POST);
    }

    @Test
    void aPostCommentNeedsThePostAndAnAuthorWithoutBlocks() {
        UUID postId = UUID.randomUUID();
        when(postComments.findById(target))
                .thenReturn(Optional.of(new PostComment(target, postId, author, "hola", NOW)));
        givenPost(postId, UUID.randomUUID());
        givenUser(author, false);
        report(ReportTargetType.POST_COMMENT, target);
        verify(reports).saveOrGetOpen(command(ReportTargetType.POST_COMMENT, target), NOW);

        when(graph.isBlockedEitherWay(me, author)).thenReturn(true);
        assertNotFound(ReportTargetType.POST_COMMENT);

        when(postAccess.requireVisible(postId, me)).thenThrow(new PostNotFoundException());
        assertNotFound(ReportTargetType.POST_COMMENT);
    }

    private void givenPost(UUID postId, UUID authorId) {
        UUID photo = UUID.randomUUID();
        when(postAccess.requireVisible(postId, me)).thenReturn(new Post(postId, authorId, event, "Cena", "Madrid",
                BigDecimal.ONE, BigDecimal.ONE, List.of(photo), photo, NOW, NOW));
    }

    private void assertNotFound(ReportTargetType type) {
        assertThatThrownBy(() -> report(type, target)).isInstanceOf(ReportTargetNotFoundException.class);
    }

    private ReportResult report(ReportTargetType type, UUID id) {
        return service.report(command(type, id));
    }

    private ReportCommand command(ReportTargetType type, UUID id) {
        return new ReportCommand(me, type, id, ReportReason.SPAM, null);
    }

    private void givenUser(UUID id, boolean isPrivate) {
        when(users.findActive(id)).thenReturn(Optional.of(new PublicUser(id, "ana", "Ana", null, null, null,
                isPrivate)));
    }

    private void givenRelationship(UUID other, boolean following, boolean blocking, boolean blockedBy) {
        when(graph.relationship(me, other))
                .thenReturn(new Relationship(following, false, false, false, blocking, blockedBy));
    }
}
