package com.revibe.backend.application.service.discovery;

import com.revibe.backend.application.ports.input.discovery.DiscoverEventsQuery;
import com.revibe.backend.application.ports.input.discovery.DiscoverEventsUseCase;
import com.revibe.backend.application.ports.input.discovery.SuggestedEventView;
import com.revibe.backend.application.ports.input.event.EventListItemView;
import com.revibe.backend.application.ports.input.user.UserCardView;
import com.revibe.backend.application.ports.output.discovery.EventDiscoveryQueryPort;
import com.revibe.backend.application.ports.output.discovery.GeoArea;
import com.revibe.backend.application.ports.output.discovery.SuggestedEvent;
import com.revibe.backend.application.ports.output.storage.FileStoragePort;
import com.revibe.backend.domain.exception.InvalidEventDataException;
import com.revibe.backend.domain.model.Event;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Planes recomendados. Qué planes salen y en qué orden está en la consulta (EventDiscoveryQueryPort). */
@Service
@RequiredArgsConstructor
public class DiscoverEventsService implements DiscoverEventsUseCase {

    private final EventDiscoveryQueryPort discovery;
    private final UserCards userCards;
    private final FileStoragePort fileStorage;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true)
    public List<SuggestedEventView> recommend(DiscoverEventsQuery query) {
        return toViews(discovery.findRecommended(query.viewerId(), Instant.now(clock), area(query),
                resolveLimit(query.limit())));
    }

    @Override
    @Transactional(readOnly = true)
    public List<SuggestedEventView> friendsPlans(UUID viewerId, @Nullable
    Integer limit) {
        Instant now = Instant.now(clock);
        return toViews(discovery.findWithFriends(viewerId, now, now.plus(FRIENDS_PLANS_WINDOW), resolveLimit(limit)));
    }

    private static int resolveLimit(@Nullable
    Integer limit) {
        return limit == null ? DEFAULT_LIMIT : Math.clamp(limit, 1, MAX_LIMIT);
    }

    @Nullable
    private static GeoArea area(DiscoverEventsQuery query) {
        if (query.lat() == null && query.lon() == null) {
            return null;
        }
        if (query.lat() == null || query.lon() == null) {
            throw new InvalidEventDataException(query.lat() == null ? "lat" : "lon", "Envía lat y lon, o ninguna");
        }
        double radius = query.radiusKm() == null ? DEFAULT_RADIUS_KM : query.radiusKm();
        // Con el ! delante, un NaN tampoco pasa
        if (!(Math.abs(query.lat()) <= 90)) {
            throw new InvalidEventDataException("lat", "La latitud debe estar entre -90 y 90");
        }
        if (!(Math.abs(query.lon()) <= 180)) {
            throw new InvalidEventDataException("lon", "La longitud debe estar entre -180 y 180");
        }
        if (!(radius > 0 && radius <= MAX_RADIUS_KM)) {
            throw new InvalidEventDataException("radiusKm",
                    "El radio debe ser mayor que 0 y de %.0f km como mucho".formatted(MAX_RADIUS_KM));
        }
        return new GeoArea(query.lat(), query.lon(), radius);
    }

    private List<SuggestedEventView> toViews(List<SuggestedEvent> events) {
        Map<UUID, UserCardView> friends = userCards.byIds(
                events.stream().flatMap(event -> event.friendIds().stream()).collect(Collectors.toSet()));
        return events.stream().map(suggested -> {
            Event event = suggested.item().event();
            var item = new EventListItemView(event, fileStorage.getUrl(event.getCoverKey()),
                    suggested.item().participantCount(), suggested.item().myStatus());
            return new SuggestedEventView(item, suggested.friendsGoingCount(),
                    UserCards.pick(friends, suggested.friendIds()), suggested.distanceKm());
        }).toList();
    }
}
