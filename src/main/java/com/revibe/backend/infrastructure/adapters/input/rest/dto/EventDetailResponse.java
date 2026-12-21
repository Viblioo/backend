package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import com.revibe.backend.application.ports.input.event.GetEventResult;
import java.util.Locale;
import org.springframework.lang.Nullable;

/**
 * Un evento visto desde dentro (GET /events/{id}): el evento, cuántos aceptados e invitados tiene y el rol y estado del
 * que lo mira. viewerRole y viewerStatus son null si no tiene fila en el evento (p. ej. un evento público visto desde
 * fuera).
 */
public record EventDetailResponse(EventResponse event, long acceptedCount, long invitedCount, @Nullable
String viewerRole, @Nullable
String viewerStatus) {

    public static EventDetailResponse from(GetEventResult result) {
        return new EventDetailResponse(
                EventResponse.from(result.event(), result.coverUrl()),
                result.acceptedCount(),
                result.invitedCount(),
                result.viewerRole() != null ? result.viewerRole().name().toLowerCase(Locale.ROOT) : null,
                result.viewerStatus() != null ? result.viewerStatus().name().toLowerCase(Locale.ROOT) : null);
    }
}
