package com.revibe.backend.application.service.discovery;

import com.revibe.backend.application.ports.input.discovery.DiscoverUsersUseCase;
import com.revibe.backend.application.ports.input.discovery.SuggestedUserView;
import com.revibe.backend.application.ports.input.discovery.SuggestionReason;
import com.revibe.backend.application.ports.input.user.UserCardView;
import com.revibe.backend.application.ports.output.discovery.GraphDiscoveryPort;
import com.revibe.backend.application.ports.output.discovery.PastPlan;
import com.revibe.backend.application.ports.output.discovery.UserCandidate;
import com.revibe.backend.application.ports.output.discovery.UserDiscoveryQueryPort;
import com.revibe.backend.application.ports.output.outbox.GraphUnavailableException;
import com.revibe.backend.application.ports.output.user.PublicUser;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/**
 * El grafo propone gente con algo en común y PostgreSQL confirma a quién se puede enseñar. Si no llega para llenar la
 * lista (o el grafo está caído), se completa con las cuentas públicas más seguidas.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DiscoverUsersService implements DiscoverUsersUseCase {

    /** Más de los que se enseñan: PostgreSQL descarta algunos. */
    static final int MAX_CANDIDATES = 200;
    static final int MAX_MUTUAL_USERS = 2;
    private static final int ADULT_AGE = 18;

    private final GraphDiscoveryPort graph;
    private final UserDiscoveryQueryPort discovery;
    private final UserCards userCards;
    private final Clock clock;

    @Override
    public List<SuggestedUserView> suggestUsers(UUID viewerId, @Nullable
    Integer limit) {
        int size = limit == null ? DEFAULT_LIMIT : Math.clamp(limit, 1, MAX_LIMIT);
        LocalDate adultsBornUntil = LocalDate.now(clock).minusYears(ADULT_AGE);

        List<Suggestion> found = new ArrayList<>(findConnected(viewerId, adultsBornUntil, size));
        if (found.size() < size) {
            List<UUID> already = found.stream().map(suggestion -> suggestion.user().id()).toList();
            discovery.findPopular(viewerId, already, adultsBornUntil, size - found.size())
                    .forEach(user -> found.add(new Suggestion(user, false, List.of(), List.of())));
        }

        Map<UUID, UserCardView> mutuals = userCards.byIds(
                found.stream().flatMap(Suggestion::mutualsToShow).collect(Collectors.toSet()));
        return found.stream().map(suggestion -> toView(suggestion, mutuals)).toList();
    }

    private List<Suggestion> findConnected(UUID viewerId, LocalDate adultsBornUntil, int size) {
        Instant now = Instant.now(clock);
        List<UserCandidate> candidates;
        try {
            candidates = graph.findUserCandidates(viewerId, now, MAX_CANDIDATES);
        } catch (GraphUnavailableException e) {
            log.warn("Sugerencias de {} sin el grafo: {}", viewerId, e.getMessage());
            return List.of();
        }
        Map<UUID, PublicUser> users = discovery
                .findSuggestable(viewerId, candidates.stream().map(UserCandidate::userId).toList(), adultsBornUntil)
                .stream()
                .collect(Collectors.toMap(PublicUser::id, Function.identity()));
        // El grafo no sabe qué planes se han cancelado
        Map<UUID, PastPlan> plans = discovery
                .findPastPlans(viewerId,
                        candidates.stream()
                                .flatMap(candidate -> candidate.sharedPlanIds().stream())
                                .collect(Collectors.toSet()),
                        now)
                .stream()
                .collect(Collectors.toMap(PastPlan::id, Function.identity()));
        return candidates.stream()
                .filter(candidate -> users.containsKey(candidate.userId()))
                .map(candidate -> new Suggestion(users.get(candidate.userId()), candidate.followsViewer(),
                        candidate.mutualIds(),
                        candidate.sharedPlanIds().stream().map(plans::get).filter(Objects::nonNull).toList()))
                .filter(suggestion -> suggestion.score() > 0)
                .sorted(Comparator.comparingInt(Suggestion::score).reversed())
                .limit(size)
                .toList();
    }

    private SuggestedUserView toView(Suggestion suggestion, Map<UUID, UserCardView> mutuals) {
        return new SuggestedUserView(userCards.of(suggestion.user()), suggestion.reason(),
                suggestion.mutualIds().size(), UserCards.pick(mutuals, suggestion.mutualsToShow().toList()),
                suggestion.sharedPlans().size(),
                suggestion.sharedPlans()
                        .stream()
                        .max(Comparator.comparing(PastPlan::startsAt))
                        .map(PastPlan::title)
                        .orElse(null));
    }

    private record Suggestion(PublicUser user, boolean followsViewer, List<UUID> mutualIds,
            List<PastPlan> sharedPlans) {

        /** Que te siga pesa como varios seguidos o planes en común. */
        int score() {
            return (followsViewer ? 5 : 0) + mutualIds.size() + sharedPlans.size();
        }

        SuggestionReason reason() {
            if (followsViewer) {
                return SuggestionReason.FOLLOWS_YOU;
            }
            if (score() == 0) {
                return SuggestionReason.POPULAR;
            }
            // De lo que más tengan en común; en empate, el plan: es más personal
            return mutualIds.size() > sharedPlans.size()
                    ? SuggestionReason.MUTUAL_FOLLOWS
                    : SuggestionReason.SHARED_PLANS;
        }

        Stream<UUID> mutualsToShow() {
            return mutualIds.stream().limit(MAX_MUTUAL_USERS);
        }
    }
}
