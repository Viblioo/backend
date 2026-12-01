package com.revibe.backend.application.service.social;

import com.revibe.backend.application.ports.output.outbox.GraphOutboxPort;
import com.revibe.backend.application.ports.output.social.FollowRepositoryPort;
import com.revibe.backend.application.ports.output.social.FriendshipRepositoryPort;
import com.revibe.backend.application.ports.output.social.SocialLockPort;
import com.revibe.backend.domain.model.Follow;
import com.revibe.backend.domain.model.Friendship;
import com.revibe.backend.domain.model.OutboxEvent;
import com.revibe.backend.domain.model.OutboxEventType;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Follows y amistades en memoria para comprobar la regla "seguimiento mutuo = amigos" sin mocks. */
class InMemorySocial {

    record Pair(UUID a, UUID b) {
    }

    final Set<Pair> follows = new HashSet<>();
    final Set<Pair> friendships = new HashSet<>();

    final FollowRepositoryPort followRepository = new FollowRepositoryPort() {
        @Override
        public Follow save(Follow follow) {
            follows.add(new Pair(follow.followerId(), follow.followedId()));
            return follow;
        }

        @Override
        public boolean exists(UUID followerId, UUID followedId) {
            return follows.contains(new Pair(followerId, followedId));
        }

        @Override
        public boolean delete(UUID followerId, UUID followedId) {
            return follows.remove(new Pair(followerId, followedId));
        }

        @Override
        public long countFollowers(UUID userId) {
            return follows.stream().filter(p -> p.b().equals(userId)).count();
        }

        @Override
        public long countFollowing(UUID userId) {
            return follows.stream().filter(p -> p.a().equals(userId)).count();
        }
    };

    final FriendshipRepositoryPort friendshipRepository = new FriendshipRepositoryPort() {
        @Override
        public Friendship save(Friendship friendship) {
            friendships.add(key(friendship.userA(), friendship.userB()));
            return friendship;
        }

        @Override
        public boolean exists(UUID a, UUID b) {
            return friendships.contains(key(a, b));
        }

        @Override
        public boolean delete(UUID a, UUID b) {
            return friendships.remove(key(a, b));
        }

        @Override
        public List<UUID> findFriendIds(UUID userId) {
            return friendships.stream()
                    .filter(p -> p.a().equals(userId) || p.b().equals(userId))
                    .map(p -> p.a().equals(userId) ? p.b() : p.a())
                    .toList();
        }
    };

    /** Lo que se ha apuntado en graph_outbox, en orden. */
    final List<OutboxEvent> outboxEvents = new ArrayList<>();

    final GraphOutboxPort outboxPort = new GraphOutboxPort() {
        @Override
        public List<OutboxEvent> findPending(int limit, int maxAttempts) {
            return List.of();
        }

        @Override
        public OutboxEvent save(OutboxEvent event) {
            outboxEvents.add(event);
            return event;
        }
    };

    /** Candados pedidos, en orden: parejas o "request:<id>". */
    final List<String> locks = new ArrayList<>();

    final SocialLockPort lock = new SocialLockPort() {
        @Override
        public void lockPair(UUID a, UUID b) {
            Pair ordered = key(a, b);
            locks.add(ordered.a() + "|" + ordered.b());
        }

        @Override
        public void lockPairOfRequest(UUID requestId) {
            locks.add("request:" + requestId);
        }
    };

    /** Lo que se apuntaría para el candado de la pareja {a, b}. */
    static String pairLock(UUID a, UUID b) {
        Pair ordered = key(a, b);
        return ordered.a() + "|" + ordered.b();
    }

    final SocialOutbox outbox = new SocialOutbox(outboxPort);

    final FollowGraph followGraph = new FollowGraph(followRepository, friendshipRepository, outbox);

    /** Tipos apuntados en el outbox, en orden. */
    List<OutboxEventType> outboxTypes() {
        return outboxEvents.stream().map(OutboxEvent::getEventType).toList();
    }

    boolean areFriends(UUID a, UUID b) {
        return friendships.contains(key(a, b));
    }

    private static Pair key(UUID a, UUID b) {
        Friendship ordered = Friendship.between(a, b);
        return new Pair(ordered.userA(), ordered.userB());
    }
}
