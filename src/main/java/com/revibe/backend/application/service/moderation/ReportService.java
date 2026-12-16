package com.revibe.backend.application.service.moderation;

import com.revibe.backend.application.ports.input.event.GetEventQuery;
import com.revibe.backend.application.ports.input.event.GetEventUseCase;
import com.revibe.backend.application.ports.input.moderation.ReportCommand;
import com.revibe.backend.application.ports.input.moderation.ReportResult;
import com.revibe.backend.application.ports.input.moderation.ReportUseCase;
import com.revibe.backend.application.ports.output.event.EventParticipantRepositoryPort;
import com.revibe.backend.application.ports.output.moderation.ReportRepositoryPort;
import com.revibe.backend.application.ports.output.moderation.ReportTarget;
import com.revibe.backend.application.ports.output.moderation.ReportTargetQueryPort;
import com.revibe.backend.application.ports.output.post.PostCommentRepositoryPort;
import com.revibe.backend.application.ports.output.security.RateLimit;
import com.revibe.backend.application.ports.output.security.RateLimiterPort;
import com.revibe.backend.application.ports.output.social.SocialGraphPort;
import com.revibe.backend.application.ports.output.user.UserQueryPort;
import com.revibe.backend.application.service.post.PostAccess;
import com.revibe.backend.domain.exception.CannotReportOwnContentException;
import com.revibe.backend.domain.exception.EventNotFoundException;
import com.revibe.backend.domain.exception.PostNotFoundException;
import com.revibe.backend.domain.exception.ReportTargetNotFoundException;
import com.revibe.backend.domain.exception.TooManyRequestsException;
import com.revibe.backend.domain.model.ParticipantStatus;
import com.revibe.backend.domain.model.PostComment;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * Solo se denuncia lo que se puede ver, con las mismas reglas que al abrirlo: si no, denunciar ids al azar diría qué
 * existe. Sin @Transactional: la única escritura es un INSERT y cada comprobación es una lectura suelta.
 */
@Service
@RequiredArgsConstructor
public class ReportService implements ReportUseCase {

    private final ReportRepositoryPort reportRepository;
    private final ReportTargetQueryPort targetQuery;
    private final GetEventUseCase getEvent;
    private final PostAccess postAccess;
    private final PostCommentRepositoryPort postCommentRepository;
    private final EventParticipantRepositoryPort participantRepository;
    private final SocialGraphPort socialGraph;
    private final UserQueryPort userQuery;
    private final RateLimiterPort rateLimiter;
    private final Clock clock;

    @Override
    public ReportResult report(ReportCommand command) {
        UUID me = command.reporterId();
        rateLimiter.tryAcquire(RateLimit.REPORTS_PER_USER, me.toString()).ifPresent(wait -> {
            throw new TooManyRequestsException(wait);
        });

        UUID targetId = command.targetId();
        UUID authorId = switch (command.targetType()) {
            case USER -> requireVisibleUser(me, targetId);
            case EVENT -> requireVisibleEvent(me, targetId);
            case PHOTO -> requireMember(me, targetQuery.findPhoto(targetId));
            case COMMENT -> requireVisibleComment(me, targetId);
            case POST -> requireVisiblePost(me, targetId);
            case POST_COMMENT -> requireVisiblePostComment(me, targetId);
        };
        if (authorId.equals(me)) {
            throw new CannotReportOwnContentException();
        }
        return reportRepository.saveOrGetOpen(command, Instant.now(clock));
    }

    /** Como en su perfil: si te ha bloqueado no existe; si le has bloqueado tú, sí se puede denunciar. */
    private UUID requireVisibleUser(UUID me, UUID userId) {
        userQuery.findActive(userId).orElseThrow(ReportTargetNotFoundException::new);
        if (!userId.equals(me) && socialGraph.relationship(me, userId).blockedBy()) {
            throw new ReportTargetNotFoundException();
        }
        return userId;
    }

    /** Las reglas del detalle del plan están en un solo sitio: si el detalle da 404, la denuncia también. */
    private UUID requireVisibleEvent(UUID me, UUID eventId) {
        try {
            return getEvent.get(new GetEventQuery(eventId, me)).event().getOwnerId();
        } catch (EventNotFoundException e) {
            throw new ReportTargetNotFoundException();
        }
    }

    /** El álbum es solo de los participantes aceptados. */
    private UUID requireMember(UUID me, Optional<ReportTarget> found) {
        ReportTarget target = found.orElseThrow(ReportTargetNotFoundException::new);
        if (!isMember(target.eventId(), me)) {
            throw new ReportTargetNotFoundException();
        }
        return target.authorId();
    }

    /** El comentario de una foto lo ve quien ve el álbum; el de un plan, quien ve el plan. */
    private UUID requireVisibleComment(UUID me, UUID commentId) {
        ReportTarget comment = targetQuery.findComment(commentId).orElseThrow(ReportTargetNotFoundException::new);
        if (comment.photoId() != null) {
            return requireMember(me, Optional.of(comment));
        }
        requireVisibleEvent(me, comment.eventId());
        return comment.authorId();
    }

    /** Las reglas están en PostAccess, como al abrirla, darle like o comentarla. */
    private UUID requireVisiblePost(UUID me, UUID postId) {
        try {
            return postAccess.requireVisible(postId, me).getAuthorId();
        } catch (PostNotFoundException e) {
            throw new ReportTargetNotFoundException();
        }
    }

    /** Como en la lista de comentarios: hay que ver la publicación, y fuera autores no activos o con un bloqueo. */
    private UUID requireVisiblePostComment(UUID me, UUID commentId) {
        PostComment comment = postCommentRepository.findById(commentId)
                .orElseThrow(ReportTargetNotFoundException::new);
        requireVisiblePost(me, comment.getPostId());
        UUID authorId = comment.getAuthorId();
        if (!authorId.equals(me) && (userQuery.findActive(authorId).isEmpty()
                || socialGraph.isBlockedEitherWay(me, authorId))) {
            throw new ReportTargetNotFoundException();
        }
        return authorId;
    }

    private boolean isMember(UUID eventId, UUID userId) {
        return participantRepository.findStatus(eventId, userId)
                .filter(status -> status == ParticipantStatus.ACCEPTED)
                .isPresent();
    }
}
