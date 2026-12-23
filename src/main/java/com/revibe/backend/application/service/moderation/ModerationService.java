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
import com.revibe.backend.application.ports.output.moderation.UserBanPort;
import com.revibe.backend.application.ports.output.post.PostCommentRepositoryPort;
import com.revibe.backend.application.ports.output.post.PostRepositoryPort;
import com.revibe.backend.application.ports.output.security.SessionPort;
import com.revibe.backend.application.ports.output.storage.FileStoragePort;
import com.revibe.backend.application.service.album.AfterCommit;
import com.revibe.backend.application.service.album.StoredFileRemover;
import com.revibe.backend.domain.exception.CannotBanModeratorException;
import com.revibe.backend.domain.exception.InvalidUserDataException;
import com.revibe.backend.domain.exception.NotModeratorException;
import com.revibe.backend.domain.exception.ReportAlreadyResolvedException;
import com.revibe.backend.domain.exception.ReportNotFoundException;
import com.revibe.backend.domain.exception.UserNotBannedException;
import com.revibe.backend.domain.model.Photo;
import com.revibe.backend.domain.model.ReportStatus;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class ModerationService implements ModerationUseCase {

    private final ModeratorPort moderators;
    private final ReportRepositoryPort reports;
    private final UserBanPort bans;
    private final SessionPort sessions;
    private final PostRepositoryPort posts;
    private final PostCommentRepositoryPort postComments;
    private final PhotoRepositoryPort photos;
    private final StoredFileRemover fileRemover;
    private final FileStoragePort fileStorage;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true)
    public ReportPage list(UUID moderatorId, ReportStatus status, @Nullable
    ReportCursor after,
            @Nullable
            Integer limit) {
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
        boolean dismiss = command.action() == ModerationAction.DISMISS;
        if (dismiss && command.banUser()) {
            throw new InvalidUserDataException("banUser", "No se puede descartar la denuncia y banear a la vez");
        }
        Instant now = Instant.now(clock);
        ReportedTarget target = reports.findTarget(command.reportId()).orElseThrow(ReportNotFoundException::new);
        List<UUID> open = command.banUser() ? ban(command, now) : reports.lockOpen(target);
        if (!open.contains(command.reportId())) {
            throw new ReportAlreadyResolvedException();
        }
        if (command.action() == ModerationAction.DELETE_CONTENT) {
            delete(target);
        }
        reports.close(dismiss ? List.of(command.reportId()) : open,
                dismiss ? ReportStatus.DISMISSED : ReportStatus.ACTIONED, command.moderatorId(), command.note(),
                now);
        log.info("Moderador {} resuelve la denuncia {}: {}{} ({} denuncias cerradas)", command.moderatorId(),
                command.reportId(), command.action(), command.banUser() ? " + baneo" : "", dismiss ? 1 : open.size());
    }

    @Override
    @Transactional
    public void unban(UUID moderatorId, UUID userId) {
        requireModerator(moderatorId);
        if (!bans.unban(userId)) {
            throw new UserNotBannedException();
        }
        log.info("Moderador {} levanta el baneo de {}", moderatorId, userId);
    }

    /**
     * Banea al autor de lo denunciado y devuelve todas las denuncias abiertas contra él y lo suyo, bloqueadas, para
     * cerrarlas de una vez. Si ya estaba baneado no falla.
     */
    private List<UUID> ban(ResolveReportCommand command, Instant now) {
        UUID author = reports.findTargetAuthor(command.reportId())
                .orElseThrow(() -> new InvalidUserDataException("banUser", "No se sabe de quién era lo denunciado"));
        if (!bans.ban(author, command.moderatorId(), command.reportId(), now) && moderators.isModerator(author)) {
            throw new CannotBanModeratorException();
        }
        // Dos veces: ahora, para que si Redis falla no quede baneado con la sesión abierta; y tras el commit, por si
        // ha iniciado sesión justo antes de que se confirme
        sessions.revokeAll(author);
        AfterCommit.run(() -> sessions.revokeAll(author));
        log.info("Moderador {} banea a {} por la denuncia {}", command.moderatorId(), author, command.reportId());
        return reports.lockOpenAgainst(author);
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
                photo.storedKeys().forEach(fileRemover::removeAfterCommit);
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
