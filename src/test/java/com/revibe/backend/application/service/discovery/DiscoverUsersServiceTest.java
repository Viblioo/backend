package com.revibe.backend.application.service.discovery;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.revibe.backend.application.ports.input.discovery.SuggestedUserView;
import com.revibe.backend.application.ports.input.discovery.SuggestionReason;
import com.revibe.backend.application.ports.output.discovery.GraphDiscoveryPort;
import com.revibe.backend.application.ports.output.discovery.PastPlan;
import com.revibe.backend.application.ports.output.discovery.UserCandidate;
import com.revibe.backend.application.ports.output.discovery.UserDiscoveryQueryPort;
import com.revibe.backend.application.ports.output.outbox.GraphUnavailableException;
import com.revibe.backend.application.ports.output.storage.FileStoragePort;
import com.revibe.backend.application.ports.output.user.PublicUser;
import com.revibe.backend.application.ports.output.user.UserQueryPort;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class DiscoverUsersServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-16T12:00:00Z");
    private static final LocalDate ADULTS = LocalDate.parse("2008-12-16");

    private final UUID me = UUID.randomUUID();
    private final PublicUser friend = user();
    private final PublicUser popular = user();

    @Mock
    private GraphDiscoveryPort graph;
    @Mock
    private UserDiscoveryQueryPort discovery;
    @Mock
    private UserQueryPort userQuery;
    @Mock
    private FileStoragePort fileStorage;

    private DiscoverUsersService service;

    @BeforeEach
    void setUp() {
        service = new DiscoverUsersService(graph, discovery, new UserCards(userQuery, fileStorage),
                Clock.fixed(NOW, ZoneOffset.UTC));
        lenient().when(discovery.findPopular(any(), any(), any(), anyInt())).thenReturn(List.of(popular));
        lenient().when(userQuery.findActiveByIds(any())).thenReturn(List.of(friend));
    }

    @Test
    void ranksByWhatTheyShareAndFillsUpWithPopularAccounts() {
        PublicUser follower = user();
        PublicUser mate = user();
        PublicUser mutual = user();
        var older = new PastPlan(UUID.randomUUID(), "Cena", NOW.minusSeconds(200));
        var latest = new PastPlan(UUID.randomUUID(), "Concierto", NOW.minusSeconds(100));
        givenCandidates(List.of(mutual, mate, follower),
                new UserCandidate(mutual.id(), false, List.of(friend.id()), List.of()),
                new UserCandidate(mate.id(), false, List.of(), List.of(latest.id(), older.id())),
                new UserCandidate(follower.id(), true, List.of(), List.of()));
        when(discovery.findPastPlans(any(), any(), any())).thenReturn(List.of(older, latest));

        List<SuggestedUserView> views = service.suggestUsers(me, null);

        assertThat(views).extracting(view -> view.user().user())
                .containsExactly(follower, mate, mutual, popular);
        assertThat(views).extracting(SuggestedUserView::reason)
                .containsExactly(SuggestionReason.FOLLOWS_YOU, SuggestionReason.SHARED_PLANS,
                        SuggestionReason.MUTUAL_FOLLOWS, SuggestionReason.POPULAR);
        assertThat(views.get(1).sharedPlanCount()).isEqualTo(2);
        assertThat(views.get(1).sharedPlanTitle()).isEqualTo("Concierto");
        assertThat(views.get(2).mutualUsers()).extracting(card -> card.user().id()).containsExactly(friend.id());
        verify(discovery).findPopular(me, List.of(follower.id(), mate.id(), mutual.id()), ADULTS, 17);
    }

    @Test
    void postgresHasTheLastWord() {
        UUID hidden = UUID.randomUUID();
        PublicUser onlyCancelledPlan = user();
        givenCandidates(List.of(onlyCancelledPlan),
                new UserCandidate(hidden, true, List.of(), List.of()),
                new UserCandidate(onlyCancelledPlan.id(), false, List.of(), List.of(UUID.randomUUID())));

        assertThat(service.suggestUsers(me, null)).extracting(view -> view.user().user()).containsExactly(popular);
    }

    @Test
    void withoutTheGraphThereAreStillPopularAccounts() {
        when(graph.findUserCandidates(any(), any(), anyInt()))
                .thenThrow(new GraphUnavailableException("caído", new RuntimeException()));

        assertThat(service.suggestUsers(me, null)).extracting(SuggestedUserView::reason)
                .containsExactly(SuggestionReason.POPULAR);
    }

    @Test
    void doesNotLookForPopularOnesWhenFull() {
        PublicUser follower = user();
        givenCandidates(List.of(follower), new UserCandidate(follower.id(), true, List.of(), List.of()));

        assertThat(service.suggestUsers(me, 0)).hasSize(1); // 0 se recorta a 1

        verify(discovery, never()).findPopular(any(), any(), any(), anyInt());
    }

    private void givenCandidates(List<PublicUser> suggestable, UserCandidate... candidates) {
        when(graph.findUserCandidates(me, NOW, DiscoverUsersService.MAX_CANDIDATES)).thenReturn(List.of(candidates));
        when(discovery.findSuggestable(me, Stream.of(candidates).map(UserCandidate::userId).toList(), ADULTS))
                .thenReturn(suggestable);
    }

    private static PublicUser user() {
        UUID id = UUID.randomUUID();
        return new PublicUser(id, "u" + id, "Test", null, null, null, false);
    }
}
