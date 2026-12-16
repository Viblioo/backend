package com.revibe.backend.application.ports.output.moderation;

import java.util.Optional;
import java.util.UUID;

/**
 * Busca lo que se denuncia de un plan (las publicaciones y sus comentarios tienen sus puertos). Vacío si no existe o ya
 * está borrado. Quién puede verlo lo decide el servicio.
 */
public interface ReportTargetQueryPort {

    /** Foto visible en la galería de su álbum. */
    Optional<ReportTarget> findPhoto(UUID photoId);

    Optional<ReportTarget> findComment(UUID commentId);
}
