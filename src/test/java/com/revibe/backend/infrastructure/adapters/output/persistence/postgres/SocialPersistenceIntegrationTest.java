package com.revibe.backend.infrastructure.adapters.output.persistence.postgres;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.revibe.backend.application.ports.output.social.FollowRepositoryPort;
import com.revibe.backend.application.ports.output.social.FollowRequestRepositoryPort;
import com.revibe.backend.application.ports.output.social.FriendshipRepositoryPort;
import com.revibe.backend.application.ports.output.social.UserBlockRepositoryPort;
import com.revibe.backend.application.ports.output.user.UserRepositoryPort;
import com.revibe.backend.domain.exception.SocialRelationConflictException;
import com.revibe.backend.domain.model.Follow;
import com.revibe.backend.domain.model.FollowRequest;
import com.revibe.backend.domain.model.FollowRequestStatus;
import com.revibe.backend.domain.model.Friendship;
import com.revibe.backend.domain.model.UserBlock;
import com.revibe.backend.support.IntegrationTest;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/** Adapters de V2__social.sql (+ V10) contra la base de datos real (ddl-auto: validate comprueba el mapeo). */
class SocialPersistenceIntegrationTest extends IntegrationTest {

    @Autowired
    private FollowRequestRepositoryPort followRequests;
    @Autowired
    private UserRepositoryPort users;
    @Autowired
    private FriendshipRepositoryPort friendships;
    @Autowired
    private FollowRepositoryPort follows;
    @Autowired
    private UserBlockRepositoryPort blocks;
    @Autowired
    private JdbcTemplate jdbc;

    private final List<UUID> createdUsers = new ArrayList<>();

    @AfterEach
    void cleanUp() {
        // ON DELETE CASCADE se lleva las filas sociales
        createdUsers.forEach(id -> jdbc.update("DELETE FROM users WHERE id = ?", id));
    }

    @Test
    void followRequestRoundTripAndPendingQueries() {
        UUID sender = user(UUID.randomUUID());
        UUID receiver = user(UUID.randomUUID());

        FollowRequest saved = followRequests.save(FollowRequest.pending(sender, receiver));

        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(followRequests.findById(saved.getId())).get()
                .extracting(FollowRequest::getStatus)
                .isEqualTo(FollowRequestStatus.PENDING);
        assertThat(followRequests.findPending(sender, receiver)).isPresent();
        assertThat(followRequests.findPending(receiver, sender)).isEmpty(); // solo en un sentido
        assertThat(followRequests.findPendingReceivedBy(receiver)).hasSize(1);
        assertThat(followRequests.findPendingSentBy(sender)).hasSize(1);
        assertThat(followRequests.findPendingReceivedBy(sender)).isEmpty();

        Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
        followRequests.save(new FollowRequest(saved.getId(), sender, receiver, FollowRequestStatus.ACCEPTED,
                saved.getCreatedAt(), now));

        assertThat(followRequests.findPending(sender, receiver)).isEmpty();
        assertThat(followRequests.findById(saved.getId())).get()
                .extracting(FollowRequest::getRespondedAt)
                .isEqualTo(now);
    }

    @Test
    void pendingRequestsAreUniquePerDirection() {
        UUID a = user(UUID.randomUUID());
        UUID b = user(UUID.randomUUID());

        followRequests.save(FollowRequest.pending(a, b));
        followRequests.save(FollowRequest.pending(b, a)); // el otro sentido sí se permite

        assertThatThrownBy(() -> followRequests.save(FollowRequest.pending(a, b)))
                .isInstanceOf(SocialRelationConflictException.class);
    }

    @Test
    void isPrivateReadsTheColumn() {
        UUID id = user(UUID.randomUUID());
        assertThat(users.isPrivate(id)).isFalse();

        jdbc.update("UPDATE users SET is_private = true WHERE id = ?", id);

        assertThat(users.isPrivate(id)).isTrue();
        assertThat(users.isPrivate(UUID.randomUUID())).isFalse();
    }

    @Test
    void friendshipRespectsPostgresUuidOrderInBothDirections() {
        // Java compara los long con signo: para Java f... < 1..., para PostgreSQL 1... < f...
        UUID low = user(UUID.fromString("10000000-0000-4000-8000-" + suffix()));
        UUID high = user(UUID.fromString("f0000000-0000-4000-8000-" + suffix()));

        Friendship saved = friendships.save(Friendship.between(high, low));

        assertThat(saved.userA()).isEqualTo(low);
        assertThat(saved.createdAt()).isNotNull();
        assertThat(friendships.exists(low, high)).isTrue();
        assertThat(friendships.exists(high, low)).isTrue();
        assertThat(friendships.findFriendIds(low)).containsExactly(high);
        assertThat(friendships.findFriendIds(high)).containsExactly(low);

        assertThat(friendships.delete(high, low)).isTrue();
        assertThat(friendships.delete(high, low)).isFalse();
        assertThat(friendships.exists(low, high)).isFalse();
    }

    @Test
    void followIsOneWay() {
        UUID a = user(UUID.randomUUID());
        UUID b = user(UUID.randomUUID());

        assertThat(follows.save(Follow.of(a, b)).createdAt()).isNotNull();

        assertThat(follows.exists(a, b)).isTrue();
        assertThat(follows.exists(b, a)).isFalse();
        assertThat(follows.countFollowers(b)).isEqualTo(1);
        assertThat(follows.countFollowing(a)).isEqualTo(1);
        assertThat(follows.countFollowers(a)).isZero();
        assertThat(follows.delete(a, b)).isTrue();
        assertThat(follows.delete(a, b)).isFalse();
    }

    @Test
    void blockIsOneWay() {
        UUID a = user(UUID.randomUUID());
        UUID b = user(UUID.randomUUID());

        blocks.save(UserBlock.of(a, b));

        assertThat(blocks.exists(a, b)).isTrue();
        assertThat(blocks.exists(b, a)).isFalse();
        assertThat(blocks.findBlockedIds(a)).containsExactly(b);
        assertThat(blocks.delete(a, b)).isTrue();
        assertThat(blocks.findBlockedIds(a)).isEmpty();
    }

    private UUID user(UUID id) {
        String name = "s_" + id.toString().replace("-", "").substring(20);
        jdbc.update("""
                INSERT INTO users (id, username, email, password_hash, first_name, birth_date, status)
                VALUES (?, ?, ?, 'x', 'Test', DATE '2000-01-01', 'active')
                """, id, name, name + "@example.com");
        createdUsers.add(id);
        return id;
    }

    private static String suffix() {
        return UUID.randomUUID().toString().substring(24);
    }
}
