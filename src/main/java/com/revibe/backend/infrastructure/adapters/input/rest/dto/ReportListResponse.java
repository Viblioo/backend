package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import com.revibe.backend.application.ports.input.moderation.ReportPage;
import com.revibe.backend.application.ports.input.moderation.ReportView;
import com.revibe.backend.application.ports.output.moderation.ReportEntry;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Una página de denuncias, para moderadores. */
public record ReportListResponse(List<Item> items,
        @Schema(description = "Pásalo como cursor para la página siguiente; null si no hay más")
        String nextCursor) {

    public record Item(UUID id,
            @Schema(description = "user, event, photo, post o post_comment")
            String targetType,
            UUID targetId,
            String reason,
            @Schema(description = "Lo que contó quien denuncia; puede ser null")
            String details,
            @Schema(description = "open, actioned o dismissed")
            String status,
            Person reporter,
            @Schema(description = "La persona denunciada o el autor de lo denunciado, aunque ya se haya borrado")
            Person targetAuthor,
            @Schema(description = "true si targetAuthor está baneado ahora")
            boolean authorBanned,
            @Schema(description = "Lo denunciado, tal como está ahora; null si ya no existe")
            Content content,
            Instant createdAt,
            @Schema(description = "null mientras está abierta")
            Instant reviewedAt,
            String reviewNote) {

        static Item from(ReportView view) {
            var entry = view.entry();
            var content = entry.content() == null
                    ? null
                    : new Content(Person.from(entry.content().author()), entry.content().text(), view.photoUrls(),
                            entry.content().photosHidden());
            return new Item(entry.id(), entry.target().type().key(), entry.target().id(), entry.reason().key(),
                    entry.details(), entry.status().key(), Person.from(entry.reporter()),
                    entry.targetAuthor() == null ? null : Person.from(entry.targetAuthor()), entry.authorBanned(),
                    content, entry.createdAt(), entry.reviewedAt(), entry.reviewNote());
        }
    }

    public record Person(UUID id, String username) {

        static Person from(ReportEntry.Person person) {
            return new Person(person.id(), person.username());
        }
    }

    public record Content(Person author,
            @Schema(description = "Bio, título y descripción del plan, título de la publicación o texto del comentario")
            String text,
            @Schema(description = "Avatar, portada del plan, la foto o todas las de la publicación")
            List<String> photoUrls,
            @Schema(description = "true si es una foto de un álbum sin revelar: no se puede ver hasta que acabe el plan")
            boolean photosHidden) {
    }

    public static ReportListResponse from(ReportPage page, @Nullable
    String nextCursor) {
        return new ReportListResponse(page.items().stream().map(Item::from).toList(), nextCursor);
    }
}
