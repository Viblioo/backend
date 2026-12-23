package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/** Que las fotos sean del álbum del plan, sin repetir, y que la portada esté entre ellas lo valida el servicio. */
public record CreatePostRequest(

        @NotNull
        UUID eventId,

        @NotBlank @Size(max = 100) // post.title es VARCHAR(100)
        String title,

        @Schema(description = "Opcional, como el pie de foto de Instagram. Admite saltos de línea", example = "Cumple de Laura 🎉") @Size(max = 2200)
        String description,

        @NotBlank @Size(max = 150) // post.place_name es VARCHAR(150)
        String placeName,

        @NotNull @DecimalMin("-90.0") @DecimalMax("90.0")
        BigDecimal lat,

        @NotNull @DecimalMin("-180.0") @DecimalMax("180.0")
        BigDecimal lon,

        @Schema(description = "Fotos del álbum del plan, en el orden en que se enseñan (de 1 a 20)") @NotEmpty(message = "Elige al menos una foto") @Size(max = 20, message = "Como mucho 20 fotos")
        List<UUID> photoIds,

        @Schema(description = "Una de photoIds") @NotNull
        UUID coverPhotoId) {
}
