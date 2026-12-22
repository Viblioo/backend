package com.revibe.backend.application.service.moderation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.revibe.backend.application.ports.input.moderation.ModerationAction;
import com.revibe.backend.application.ports.input.moderation.ResolveReportCommand;
import com.revibe.backend.application.ports.output.album.PhotoRepositoryPort;
import com.revibe.backend.application.ports.output.moderation.ModeratorPort;
import com.revibe.backend.application.ports.output.moderation.ReportRepositoryPort;
import com.revibe.backend.application.ports.output.moderation.ReportedTarget;
import com.revibe.backend.application.ports.output.moderation.UserBanPort;
import com.revibe.backend.application.ports.output.post.PostCommentRepositoryPort;
import com.revibe.backend.application.ports.output.post.PostRepositoryPort;
import com.revibe.backend.application.ports.output.security.SessionPort;
import com.revibe.backend.application.ports.output.storage.FileStoragePort;
import com.revibe.backend.application.service.album.StoredFileRemover;
import com.revibe.backend.domain.exception.CannotBanModeratorException;
import com.revibe.backend.domain.exception.InvalidUserDataException;
import com.revibe.backend.domain.exception.NotModeratorException;
import com.revibe.backend.domain.exception.ReportAlreadyResolvedException;
import com.revibe.backend.domain.exception.ReportNotFoundException;
import com.revibe.backend.domain.exception.UserNotBannedException;
import com.revibe.backend.domain.model.MediaType;
import com.revibe.backend.domain.model.Photo;
import com.revibe.backend.domain.model.PhotoStatus;
import com.revibe.backend.domain.model.ReportStatus;
import com.revibe.backend.domain.model.ReportTargetType;
import java.time.Clock;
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
class ModerationServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-01T10:00:00Z");

    private final UUID moderator = UUID.randomUUID();
    private final UUID report = UUID.randomUUID();
    private final UUID otherReport = UUID.randomUUID();
    private final UUID target = UUID.randomUUID();
    private final UUID author = UUID.randomUUID();

    @Mock
    private ModeratorPort moderators;
    @Mock
    private ReportRepositoryPort reports;
    @Mock
    private UserBanPort bans;
    @Mock
    private SessionPort sessions;
    @Mock
    private PostRepositoryPort posts;
    @Mock
    private PostCommentRepositoryPort postComments;
    @Mock
    private PhotoRepositoryPort photos;
    @Mock
    private FileStoragePort storage;

    private ModerationService service;

    @BeforeEach
    void setUp() {
        service = new ModerationService(moderators, reports, bans, sessions, posts, postComments, photos,
                new StoredFileRemover(storage), storage, Clock.fixed(NOW, ZoneOffset.UTC));
        lenient().when(moderators.isModerator(moderator)).thenReturn(true);
    }

    @Test
    void onlyForModerators() {
        UUID someone = UUID.randomUUID();
        var command = new ResolveReportCommand(someone, report, ModerationAction.DELETE_CONTENT, true, null);

        assertThatThrownBy(() -> service.list(someone, ReportStatus.OPEN, null, null))
                .isInstanceOf(NotModeratorException.class);
        assertThatThrownBy(() -> service.resolve(command)).isInstanceOf(NotModeratorException.class);
        assertThatThrownBy(() -> service.unban(someone, target)).isInstanceOf(NotModeratorException.class);
        verifyNoInteractions(reports, bans, sessions, posts, postComments, photos);
    }

    @Test
    void deletingContentClosesEveryOpenReportAboutIt() {
        givenOpen(ReportTargetType.POST);
        resolve(ModerationAction.DELETE_CONTENT);
        verify(posts).delete(target);
        verify(reports).close(List.of(report, otherReport), ReportStatus.ACTIONED, moderator, "nota", NOW);

        givenOpen(ReportTargetType.POST_COMMENT);
        resolve(ModerationAction.DELETE_CONTENT);
        verify(postComments).delete(target);
    }

    @Test
    void deletingAPhotoAlsoRemovesTheFile() {
        givenOpen(ReportTargetType.PHOTO);
        Photo photo = photo(PhotoStatus.READY);
        when(photos.findById(target)).thenReturn(Optional.of(photo));

        resolve(ModerationAction.DELETE_CONTENT);

        assertThat(photo.getStatus()).isEqualTo(PhotoStatus.DELETED);
        verify(photos).update(photo);
        verify(storage).delete("key");
    }

    @Test
    void contentAlreadyGoneJustClosesTheReport() {
        givenOpen(ReportTargetType.PHOTO);
        when(photos.findById(target)).thenReturn(Optional.of(photo(PhotoStatus.DELETED)));

        resolve(ModerationAction.DELETE_CONTENT);

        verify(photos, never()).update(any());
        verify(reports).close(any(), eq(ReportStatus.ACTIONED), any(), any(), any());
    }

    @Test
    void dismissingClosesOnlyThatReport() {
        givenOpen(ReportTargetType.POST);

        resolve(ModerationAction.DISMISS);

        verify(reports).close(List.of(report), ReportStatus.DISMISSED, moderator, "nota", NOW);
        verifyNoInteractions(posts);
    }

    @Test
    void peopleAndEventsAreNotDeleted() {
        givenOpen(ReportTargetType.USER);
        assertThatThrownBy(() -> resolve(ModerationAction.DELETE_CONTENT))
                .isInstanceOf(InvalidUserDataException.class);
        verify(reports, never()).close(any(), any(), any(), any(), any());

        resolve(ModerationAction.MARK_ACTIONED);
        verify(reports).close(List.of(report, otherReport), ReportStatus.ACTIONED, moderator, "nota", NOW);
    }

    @Test
    void unknownReport() {
        when(reports.findTarget(report)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> resolve(ModerationAction.DISMISS)).isInstanceOf(ReportNotFoundException.class);
    }

    @Test
    void alreadyResolvedReport() {
        var reported = new ReportedTarget(ReportTargetType.POST, target);
        when(reports.findTarget(report)).thenReturn(Optional.of(reported));
        when(reports.lockOpen(reported)).thenReturn(List.of(otherReport));

        assertThatThrownBy(() -> resolve(ModerationAction.DELETE_CONTENT))
                .isInstanceOf(ReportAlreadyResolvedException.class);
        verifyNoInteractions(posts);
    }

    @Test
    void banningClosesEverythingAgainstTheAuthorAndTheirSessions() {
        givenReportAgainst(author);
        when(bans.ban(author, moderator, report, NOW)).thenReturn(true);
        when(reports.lockOpenAgainst(author)).thenReturn(List.of(report, otherReport));

        resolveAndBan(ModerationAction.DELETE_CONTENT);

        verify(posts).delete(target);
        verify(sessions, atLeastOnce()).revokeAll(author);
        verify(reports).close(List.of(report, otherReport), ReportStatus.ACTIONED, moderator, "nota", NOW);
    }

    @Test
    void moderatorsCannotBeBanned() {
        givenReportAgainst(moderator); // ni a uno mismo

        assertThatThrownBy(() -> resolveAndBan(ModerationAction.MARK_ACTIONED))
                .isInstanceOf(CannotBanModeratorException.class);
        verifyNoInteractions(sessions);
        verify(reports, never()).close(any(), any(), any(), any(), any());
    }

    @Test
    void someoneAlreadyBannedJustClosesTheReport() {
        givenReportAgainst(author);
        when(reports.lockOpenAgainst(author)).thenReturn(List.of(report));

        resolveAndBan(ModerationAction.MARK_ACTIONED);

        verify(reports).close(List.of(report), ReportStatus.ACTIONED, moderator, "nota", NOW);
    }

    @Test
    void dismissingAndBanningMakesNoSense() {
        assertThatThrownBy(() -> resolveAndBan(ModerationAction.DISMISS))
                .isInstanceOf(InvalidUserDataException.class);
        verifyNoInteractions(bans, reports);
    }

    @Test
    void unbansOnlySomeoneBanned() {
        when(bans.unban(author)).thenReturn(true, false);

        service.unban(moderator, author);
        assertThatThrownBy(() -> service.unban(moderator, author)).isInstanceOf(UserNotBannedException.class);
    }

    private void givenOpen(ReportTargetType type) {
        var reported = new ReportedTarget(type, target);
        when(reports.findTarget(report)).thenReturn(Optional.of(reported));
        when(reports.lockOpen(reported)).thenReturn(List.of(report, otherReport));
    }

    private void resolve(ModerationAction action) {
        service.resolve(new ResolveReportCommand(moderator, report, action, false, "nota"));
    }

    private void resolveAndBan(ModerationAction action) {
        service.resolve(new ResolveReportCommand(moderator, report, action, true, "nota"));
    }

    private void givenReportAgainst(UUID author) {
        when(reports.findTarget(report)).thenReturn(Optional.of(new ReportedTarget(ReportTargetType.POST, target)));
        when(reports.findTargetAuthor(report)).thenReturn(Optional.of(author));
    }

    private Photo photo(PhotoStatus status) {
        return new Photo(target, UUID.randomUUID(), UUID.randomUUID(), "key", "image/jpeg", 10, 10, 10, "blur", status,
                0, 0, NOW, NOW, MediaType.PHOTO, null, null, null);
    }
}
