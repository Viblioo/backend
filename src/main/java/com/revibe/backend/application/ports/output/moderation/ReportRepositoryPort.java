package com.revibe.backend.application.ports.output.moderation;

import com.revibe.backend.application.ports.input.moderation.ReportCommand;
import com.revibe.backend.application.ports.input.moderation.ReportResult;
import com.revibe.backend.domain.model.ReportStatus;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public interface ReportRepositoryPort {

    /** Guarda la denuncia o devuelve la que esa persona ya tiene abierta sobre lo mismo. Vale con dos a la vez. */
    ReportResult saveOrGetOpen(ReportCommand report, UUID targetAuthorId, Instant now);

    /** Denuncias en ese estado de la más antigua a la más nueva por (createdAt, id), después de {@code after}. */
    List<ReportEntry> findPage(ReportStatus status, @Nullable
    ReportCursor after, int limit);

    Optional<ReportedTarget> findTarget(UUID reportId);

    /** De quién es lo denunciado, aunque ya no exista. */
    Optional<UUID> findTargetAuthor(UUID reportId);

    /**
     * Ids de las denuncias abiertas sobre eso, bloqueadas hasta el final de la transacción: dos moderadores a la vez
     * con lo mismo van uno detrás de otro, y el segundo ya las ve cerradas.
     */
    List<UUID> lockOpen(ReportedTarget target);

    /** Como lockOpen, pero todas las denuncias abiertas contra esa persona y contra cualquier cosa suya. */
    List<UUID> lockOpenAgainst(UUID authorId);

    void close(Collection<UUID> reportIds, ReportStatus status, UUID moderatorId, @Nullable
    String note, Instant now);
}
