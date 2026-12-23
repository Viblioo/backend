package com.revibe.backend.application.service.discovery;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.revibe.backend.application.ports.input.discovery.DiscoverEventsQuery;
import com.revibe.backend.application.ports.output.discovery.EventDiscoveryQueryPort;
import com.revibe.backend.application.ports.output.discovery.GeoArea;
import com.revibe.backend.application.ports.output.discovery.SuggestedEvent;
import com.revibe.backend.application.ports.output.event.EventListItem;
import com.revibe.backend.application.ports.output.storage.FileStoragePort;
import com.revibe.backend.application.ports.output.user.PublicUser;
import com.revibe.backend.application.ports.output.user.UserQueryPort;
import com.revibe.backend.domain.exception.InvalidEventDataException;
import com.revibe.backend.domain.model.Event;
import com.revibe.backend.domain.model.EventStatus;
import com.revibe.backend.domain.model.EventVisibility;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class DiscoverEventsServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-16T12:00:00Z");

    private final UUID me = UUID.randomUUID();
    private final PublicUser friend = new PublicUser(UUID.randomUUID(), "ana", "Ana", null, null, null, false);
    private final Event event = new Event(UUID.randomUUID(), UUID.randomUUID(), "Cena", null, (short) 1, null, null,
            null, NOW.plusSeconds(60), NOW.plusSeconds(120), EventVisibility.PUBLIC, null, "cover.jpg", "EUR",
            EventStatus.ACTIVE, NOW, NOW);

    @Mock
    private EventDiscoveryQueryPort discovery;
    @Mock
    private UserQueryPort userQuery;
    @Mock
    private FileStoragePort fileStorage;

    private DiscoverEventsService service;

    @BeforeEach
    void setUp() {
        service = new DiscoverEventsService(discovery, new UserCards(userQuery, fileStorage), fileStorage,
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void addsTheCoverAndTheFriendsWhoGo() {
        when(discovery.findRecommended(any(), any(), any(), anyInt())).thenReturn(
                List.of(new SuggestedEvent(new EventListItem(event, 7, null), 4, List.of(friend.id()), 2.5)));
        when(userQuery.findActiveByIds(Set.of(friend.id()))).thenReturn(List.of(friend));
        doReturn("https://cover").when(fileStorage).getUrl("cover.jpg");
        doReturn(null).when(fileStorage).getUrl(null); // sin avatar

        var view = service.recommend(query(null, null, null, null)).getFirst();

        assertThat(view.item().coverUrl()).isEqualTo("https://cover");
        assertThat(view.item().participantCount()).isEqualTo(7);
        assertThat(view.friendsGoingCount()).isEqualTo(4);
        assertThat(view.friendsGoing()).extracting(card -> card.user().username()).containsExactly("ana");
        assertThat(view.distanceKm()).isEqualTo(2.5);
    }

    @Test
    void usesDefaultsAndLimits() {
        service.recommend(query(null, null, null, null));
        verify(discovery).findRecommended(me, NOW, null, 20);

        service.recommend(query(40.4, -3.7, null, 1000));
        verify(discovery).findRecommended(me, NOW, new GeoArea(40.4, -3.7, 25), 50);
    }

    @Test
    void friendsPlansAreThoseOfTheNextWeek() {
        service.friendsPlans(me, 5);

        verify(discovery).findWithFriends(me, NOW, NOW.plus(Duration.ofDays(7)), 5);
    }

    @Test
    void rejectsAWrongArea() {
        for (var wrong : List.of(query(40.0, null, null, null), query(null, 3.0, null, null),
                query(90.1, 0.0, null, null), query(0.0, -180.1, null, null), query(Double.NaN, 0.0, null, null),
                query(0.0, 0.0, 0.0, null), query(0.0, 0.0, 500.1, null))) {
            assertThatThrownBy(() -> service.recommend(wrong)).isInstanceOf(InvalidEventDataException.class);
        }
        verifyNoInteractions(discovery);
    }

    private DiscoverEventsQuery query(Double lat, Double lon, Double radiusKm, Integer limit) {
        return new DiscoverEventsQuery(me, lat, lon, radiusKm, limit);
    }
}
