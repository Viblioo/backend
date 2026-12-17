package com.revibe.backend.application.service.moderation;

import com.revibe.backend.application.ports.input.moderation.ModerationAction;
import com.revibe.backend.application.ports.input.moderation.ModerationUseCase;
import com.revibe.backend.application.ports.input.moderation.ReportPage;
import com.revibe.backend.application.ports.input.moderation.ReportView;
import com.revibe.backend.application.ports.input.moderation.ResolveReportCommand;
import com.revibe.backend.application.ports.output.album.PhotoRepositoryPort;
import com.revibe.backend.application.ports.output.moderation.ModeratorPort;
import com.revibe.backend.application.ports.output.moderation.ReportCursor;
import com.revibe.backend.application.ports.output.moderation.ReportEntry;
import com.revibe.backend.application.ports.output.moderation.ReportRepositoryPort;
import com.revibe.backend.application.ports.output.moderation.ReportedTarget;
import com.revibe.backend.application.ports.output.post.PostCommentRepositoryPort;
import com.revibe.backend.application.ports.output.post.PostRepositoryPort;
import com.revibe.backend.application.ports.output.storage.FileStoragePort;
import com.revibe.backend.application.service.album.StoredFileRemover;
import com.revibe.backend.domain.exception.InvalidUserDataException;
import com.revibe.backend.domain.exception.NotModeratorException;
import com.revibe.backend.domain.exception.ReportAlreadyResolvedException;
import com.revibe.backend.domain.exception.ReportNotFoundException;
import com.revibe.backend.domain.model.Photo;
import com.revibe.backend.domain.model.ReportStatus;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ModerationService implements ModerationUseCase {

    private final ModeratorPort moderators;
    private final ReportRepositoryPort reports;
    private final PostRepositoryPort posts;
    private final PostCommentRepositoryPort postComments;
    private final PhotoRepositoryPort photos;
    private final StoredFileRemover fileRemover;
    private final FileStoragePort fileStorage;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true)
    public ReportPage list(UUID moderatorId, ReportStatus status, @Nullable ReportCursor after,
            @Nullable Integer limit) {
        requireModerator(moderatorId);
        int size = limit == null ? DEFAULT_LIMIT : Math.clamp(limit, 1, MAX_LIMIT);
        // Se pide una de más para saber si hay otra página sin hacer un COUNT
        List<ReportEntry> rows = reports.findPage(status, after, size + 1);
        boolean hasMore = rows.size() > size;
        List<ReportEntry> page = hasMore ? rows.subList(0, size) : rows;
        ReportCursor next = hasMore ? new ReportCursor(page.getLast().createdAt(), page.getLast().id()) : null;
        return new ReportPage(page.stream().map(this::view).toList(), next);
    }

    @Override
    @Transactional
    public void resolve(ResolveReportCommand command) {
        requireModerator(command.moderatorId());
        ReportedTarget target = reports.findTarget(command.reportId()).orElseThrow(ReportNotFoundException::new);
        List<UUID> open = reports.lockOpen(target);
        if (!open.contains(command.reportId())) {
            throw new ReportAlreadyResolvedException();
        }
        if (command.action() == ModerationAction.DELETE_CONTENT) {
            delete(target);
        }
        boolean dismiss = command.action() == ModerationAction.DISMISS;
        reports.close(dismiss ? List.of(command.reportId()) : open,
                dismiss ? ReportStatus.DISMISSED : ReportStatus.ACTIONED, command.moderatorId(), command.note(),
                Instant.now(clock));
    }

    /** Si ya lo había borrado su autor no falla: el resultado es el mismo. */
    private void delete(ReportedTarget target) {
        switch (target.type()) {
            // Como cuando la borra su autor: las fotos son del álbum y se quedan en él
            case POST -> posts.delete(target.id());
            case POST_COMMENT -> postComments.delete(target.id());
            case PHOTO -> photos.findById(target.id()).filter(Photo::isVisibleInGallery).ifPresent(photo -> {
                // Desaparece también de las publicaciones que la usan
                photo.deleteByModerator();
                photos.update(photo);
                fileRemover.removeAfterCommit(photo.getStorageKey());
            });
            case USER, EVENT -> throw new InvalidUserDataException("action",
                    "Las personas y los planes no se pueden borrar desde aquí");
        }
    }

    private ReportView view(ReportEntry entry) {
        return new ReportView(entry, entry.content() == null
                ? List.of()
                : entry.content().photoKeys().stream().map(fileStorage::getUrl).toList());
    }

    private void requireModerator(UUID userId) {
        if (!moderators.isModerator(userId)) {
            throw new NotModeratorException();
        }
    }
}
