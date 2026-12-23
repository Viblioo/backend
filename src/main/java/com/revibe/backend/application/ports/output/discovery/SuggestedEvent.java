package com.revibe.backend.application.ports.output.discovery;

import com.revibe.backend.application.ports.output.event.EventListItem;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Un plan al que se puede unir quien mira.
 *
 * @param friendIds
 *            algunos de los amigos que van; friendsGoingCount son todos
 * @param distanceKm
 *            null si no se busca por zona o el plan no tiene coordenadas
 */
public record SuggestedEvent(EventListItem item, long friendsGoingCount, List<UUID> friendIds, @Nullable
Double distanceKm) {
}
