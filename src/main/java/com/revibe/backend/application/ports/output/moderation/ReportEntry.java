package com.revibe.backend.application.ports.output.moderation;

import com.revibe.backend.domain.model.ReportReason;
import com.revibe.backend.domain.model.ReportStatus;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Una denuncia como la ve un moderador.
 *
 * @param targetAuthor
 *            la persona denunciada o el autor de lo denunciado, aunque ya no exista
 * @param authorBanned
 *            si esa persona está baneada ahora
 * @param content
 *            lo denunciado, tal como está ahora; null si ya no existe
 */
public record ReportEntry(UUID id, ReportedTarget target, ReportReason reason, @Nullable
String details,
        ReportStatus status, Person reporter, @Nullable
        Person targetAuthor, boolean authorBanned, @Nullable
        Content content, Instant createdAt,
        @Nullable
        Instant reviewedAt, @Nullable
        String reviewNote) {

    public record Person(UUID id, String username) {
    }

    /**
     * @param text
     *            bio, título y descripción del plan, título y descripción de la publicación o texto del comentario;
     *            null si no tiene
     * @param photoKeys
     *            avatar, portada del plan, la foto o todas las de la publicación
     * @param photosHidden
     *            es una foto de un álbum sin revelar: hasta entonces nadie la ve, tampoco los moderadores
     */
    public record Content(Person author, @Nullable
    String text, List<String> photoKeys, boolean photosHidden) {
    }
}
