package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.UUID;

/** Cuerpo para comentar una publicación. */
public record CreateCommentRequest(
        @Schema(description = "Se quitan los espacios del principio y del final", example = "¡Qué buena noche!") @NotBlank @Size(max = 1000)
        String body,
        @Schema(description = "Para responder: id del comentario. Si es una respuesta, la nueva va a su mismo hilo. Sin él, comenta la publicación")
        UUID replyToId) {

    @Override
    public String toString() {
        return "CreateCommentRequest[body=<%d caracteres>]".formatted(body == null ? 0 : body.length());
    }
}
