package com.revibe.backend.application.ports.input.moderation;

import com.revibe.backend.application.ports.output.moderation.ReportCursor;
import com.revibe.backend.domain.model.ReportStatus;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Lo que hacen los moderadores. Al resto, NotModeratorException. */
public interface ModerationUseCase {

    int DEFAULT_LIMIT = 30;
    int MAX_LIMIT = 100;

    /** Denuncias en ese estado, de la más antigua a la más nueva. */
    ReportPage list(UUID moderatorId, ReportStatus status, @Nullable
    ReportCursor after, @Nullable
    Integer limit);

    /** Cierra una denuncia abierta. Si ya estaba cerrada, ReportAlreadyResolvedException. */
    void resolve(ResolveReportCommand command);

    /** Quita el baneo. Si no estaba baneado, UserNotBannedException. */
    void unban(UUID moderatorId, UUID userId);
}
