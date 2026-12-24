package com.revibe.backend.application.ports.output.discovery;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Planes a los que {@code viewerId} se puede unir ahora mismo: activos, sin empezar y con sitio, públicos o de solo
 * amigos de un amigo suyo. Nunca los suyos ni los que ha descartado, ni aquellos con los que ya tiene relación (está,
 * le han invitado, lo rechazó, se fue o le expulsaron), ni con un bloqueo con el owner.
 */
public interface EventDiscoveryQueryPort {

    /**
     * Los que más le pueden interesar primero: por amigos que van, cercanía, categorías a las que suele ir y si
     * empiezan pronto. Con {@code area}, solo los de dentro.
     */
    List<SuggestedEvent> findRecommended(UUID viewerId, Instant now, @Nullable
    GeoArea area, int limit);

    /** Los que empiezan antes de {@code until} y a los que va algún amigo, por fecha de inicio. */
    List<SuggestedEvent> findWithFriends(UUID viewerId, Instant now, Instant until, int limit);
}
