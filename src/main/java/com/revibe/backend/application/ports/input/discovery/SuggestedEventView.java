package com.revibe.backend.application.ports.input.discovery;

import com.revibe.backend.application.ports.input.event.EventListItemView;
import com.revibe.backend.application.ports.input.user.UserCardView;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** Un plan recomendado, con algunos de los amigos que van. */
public record SuggestedEventView(EventListItemView item, long friendsGoingCount, List<UserCardView> friendsGoing,
        @Nullable
        Double distanceKm) {
}
