package com.revibe.backend.application.ports.input.moderation;

public interface ReportUseCase {

    /**
     * Denuncia algo que quien denuncia puede ver. Si no existe o no lo ve, ReportTargetNotFoundException; si es suyo,
     * CannotReportOwnContentException.
     */
    ReportResult report(ReportCommand command);
}
