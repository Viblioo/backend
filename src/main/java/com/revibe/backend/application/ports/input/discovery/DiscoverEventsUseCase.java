package com.revibe.backend.application.ports.input.discovery;

import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public interface DiscoverEventsUseCase {

    int DEFAULT_LIMIT = 20;
    int MAX_LIMIT = 50;
    double DEFAULT_RADIUS_KM = 25;
    double MAX_RADIUS_KM = 500;
    Duration FRIENDS_PLANS_WINDOW = Duration.ofDays(7);

    /**
     * Planes recomendados, mejores primero. {@code limit} se recorta a [1, {@link #MAX_LIMIT}]. 400 si las coordenadas
     * o el radio no son válidos, o si llega solo una de las dos.
     */
    List<SuggestedEventView> recommend(DiscoverEventsQuery query);

    /**
     * Planes de los próximos {@link #FRIENDS_PLANS_WINDOW} a los que va algún amigo y a los que {@code viewerId} se
     * puede unir, los que antes empiezan primero.
     */
    List<SuggestedEventView> friendsPlans(UUID viewerId, @Nullable
    Integer limit);
}
