package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * Cuerpo del PATCH de un evento. Todo es opcional: lo que no viene (null) no se cambia. Las anotaciones solo validan
 * los campos que llegan; lo que depende de varios campos (fechas, lat/lon juntos) lo valida el servicio.
 */
public record UpdateEventRequest(

        @Size(max = 100) // event.title es VARCHAR(100)
        String title,

        @Size(max = 2000)
        String description,

        @Positive
        Short categoryId,

        @Size(max = 150) // event.place_name es VARCHAR(150)
        String placeName,

        @DecimalMin("-90.0") @DecimalMax("90.0")
        BigDecimal lat,

        @DecimalMin("-180.0") @DecimalMax("180.0")
        BigDecimal lon,

        @Future
        Instant startsAt,

        @Future
        Instant endsAt,

        @Pattern(regexp = "PUBLIC|PRIVATE|FRIENDS", message = "visibility debe ser PUBLIC, PRIVATE o FRIENDS")
        String visibility,

        @Min(value = 2, message = "maxParticipants debe ser al menos 2") // CHECK (max_participants >= 2)
        Integer maxParticipants,

        @Size(max = 512)
        String coverKey, // opcional; el backend valida que pertenece al usuario

        @Pattern(regexp = "[A-Z]{3}", message = "currency debe ser un código ISO de 3 letras")
        String currency) {
}
