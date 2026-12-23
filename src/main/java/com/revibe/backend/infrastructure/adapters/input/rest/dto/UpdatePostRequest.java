package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Cuerpo del PATCH de una publicación. Todo es opcional: lo que no viene (null) no se cambia. El evento no se puede
 * cambiar.
 */
public record UpdatePostRequest(

        @Size(max = 100)
        String title,

        @Schema(description = "Vacía (\"\") quita la descripción") @Size(max = 2200)
        String description,

        @Size(max = 150)
        String placeName,

        @Schema(description = "Junto con lon") @DecimalMin("-90.0") @DecimalMax("90.0")
        BigDecimal lat,

        @Schema(description = "Junto con lat") @DecimalMin("-180.0") @DecimalMax("180.0")
        BigDecimal lon,

        @Schema(description = "Sustituye todas las fotos y su orden. Tienen que ser del álbum del mismo plan") @Size(min = 1, max = 20, message = "Entre 1 y 20 fotos")
        List<UUID> photoIds,

        @Schema(description = "Una de las fotos (las nuevas si vienen photoIds)")
        UUID coverPhotoId) {
}
