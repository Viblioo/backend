package com.revibe.backend.application.ports.output.moderation;

import com.revibe.backend.application.ports.input.moderation.ReportCommand;
import com.revibe.backend.application.ports.input.moderation.ReportResult;
import java.time.Instant;

public interface ReportRepositoryPort {

    /** Guarda la denuncia o devuelve la que esa persona ya tiene abierta sobre lo mismo. Vale con dos a la vez. */
    ReportResult saveOrGetOpen(ReportCommand report, Instant now);
}
