package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import com.revibe.backend.application.ports.input.event.EventListItemView;
import java.util.Locale;
import org.springframework.lang.Nullable;

/** Un plan de la lista del mapa. myStatus en minúsculas, o null si no tienes relación con el evento. */
public record EventListItemResponse(EventResponse event, long participantCount, @Nullable
String myStatus) {

    public static EventListItemResponse from(EventListItemView view) {
        return new EventListItemResponse(EventResponse.from(view.event(), view.coverUrl()), view.participantCount(),
                view.myStatus() != null ? view.myStatus().name().toLowerCase(Locale.ROOT) : null);
    }
}
