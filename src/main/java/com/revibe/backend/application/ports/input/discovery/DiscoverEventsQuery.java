package com.revibe.backend.application.ports.input.discovery;

import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * @param lat
 *            con {@code lon}, para buscar alrededor de ese punto; los dos null = en cualquier sitio
 * @param radiusKm
 *            null = {@link DiscoverEventsUseCase#DEFAULT_RADIUS_KM}
 */
public record DiscoverEventsQuery(UUID viewerId, @Nullable
Double lat, @Nullable
Double lon, @Nullable
Double radiusKm, @Nullable
Integer limit) {

    // Sin la posición: que no acabe en los logs
    @Override
    public String toString() {
        return "DiscoverEventsQuery[viewerId=%s]".formatted(viewerId);
    }
}
