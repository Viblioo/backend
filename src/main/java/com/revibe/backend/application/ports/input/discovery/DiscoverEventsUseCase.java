package com.revibe.backend.application.ports.input.discovery;

import java.util.List;

public interface DiscoverEventsUseCase {

    int DEFAULT_LIMIT = 20;
    int MAX_LIMIT = 50;
    double DEFAULT_RADIUS_KM = 25;
    double MAX_RADIUS_KM = 500;

    /**
     * Planes recomendados, mejores primero. {@code limit} se recorta a [1, {@link #MAX_LIMIT}]. 400 si las coordenadas
     * o el radio no son válidos, o si llega solo una de las dos.
     */
    List<SuggestedEventView> recommend(DiscoverEventsQuery query);
}
