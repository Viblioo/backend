package com.revibe.backend.application.service.social;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.revibe.backend.application.event.NotificationRequest;
import com.revibe.backend.application.ports.input.social.FollowOutcome;
import com.revibe.backend.application.ports.input.social.FollowStats;
import com.revibe.backend.application.ports.input.social.SocialTargetCommand;
import com.revibe.backend.application.ports.output.social.FollowRequestRepositoryPort;
import com.revibe.backend.application.ports.output.social.SocialGraphPort;
import com.revibe.backend.application.ports.output.user.UserRepositoryPort;
import com.revibe.backend.domain.exception.InvalidUserDataException;
import com.revibe.backend.domain.exception.SocialRelationConflictException;
import com.revibe.backend.domain.exception.SocialRelationNotFoundException;
import com.revibe.backend.domain.exception.UserNotFoundException;
import com.revibe.backend.domain.model.FollowRequest;
import com.revibe.backend.domain.model.FollowRequestStatus;
import com.revibe.backend.domain.model.NotificationType;
import com.revibe.backend.domain.model.OutboxEventType;
import com.revibe.backend.domain.model.User;
import com.revibe.backend.domain.model.UserStatus;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

@ExtendWith(MockitoExtension.class)
class FollowServiceTest {

    static final Instant NOW = Instant.parse("2026-12-01T10:00:00Z");
    static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    @Mock
    FollowRequestRepositoryPort requests;
    @Mock
    UserRepositoryPort users;
    @Mock
    SocialGraphPort socialGraph;
    @Mock
    ApplicationEventPublisher events;

    InMemorySocial social;
    FollowService service;
    final UUID me = UUID.randomUUID();
    final UUID other = UUID.randomUUID();
    final UUID requestId = UUID.randomUUID();

    static User user(UUID id, UserStatus status) {
        return new User(id, "u", "u@example.com", "h", "U", null, LocalDate.of(2000, 1, 1), status, NOW);
    }

    static FollowRequest pending(UUID id, UUID sender, UUID receiver) {
        return new FollowRequest(id, sender, receiver, FollowRequestStatus.PENDING, NOW, null);
    }

    @BeforeEach
    void setUp() {
        social = new InMemorySocial();
        service = new FollowService(social.followRepository, requests, users, social.followGraph,
                new SocialTargets(users, socialGraph), social.lock, events, CLOCK);
        lenient().when(requests.save(any())).thenAnswer(inv -> {
            FollowRequest request = inv.getArgument(0);
            return pending(requestId, request.getSenderId(), request.getReceiverId());
        });
        lenient().when(users.findById(any()))
                .thenAnswer(inv -> Optional.of(user(inv.getArgument(0),
                        UserStatus.ACTIVE)));
    }

    SocialTargetCommand follow(UUID from, UUID to) {
        return new SocialTargetCommand(from, to);
    }

    @Test
    void followingAPublicAccountIsImmediate() {
        assertThat(service.follow(follow(me, other))).isEqualTo(FollowOutcome.FOLLOWING);

        assertThat(social.followRepository.exists(me, other)).isTrue();
        assertThat(social.areFriends(me, other)).isFalse(); // solo en un sentido
        verify(requests, never()).save(any());
        assertThat(social.outboxTypes()).containsExactly(OutboxEventType.FOLLOW_ADDED);
        assertThat(social.outboxEvents.getFirst().getPayload())
                .isEqualTo("{\"followerId\":\"%s\",\"followedId\":\"%s\"}".formatted(me, other));
        verify(events).publishEvent(NotificationRequest.fromUser(NotificationType.FOLLOW, other, me));
    }

    @Test
    void followingBackMakesThemFriends() {
        service.follow(follow(other, me));

        service.follow(follow(me, other));

        assertThat(social.areFriends(me, other)).isTrue();
        assertThat(social.outboxTypes()).containsExactly(OutboxEventType.FOLLOW_ADDED, OutboxEventType.FOLLOW_ADDED,
                OutboxEventType.FRIEND_ADDED);
    }

    @Test
    void followingAPrivateAccountCreatesARequest() {
        when(users.isPrivate(other)).thenReturn(true);

        assertThat(service.follow(follow(me, other))).isEqualTo(FollowOutcome.REQUESTED);

        var saved = ArgumentCaptor.forClass(FollowRequest.class);
        verify(requests).save(saved.capture());
        assertThat(saved.getValue().getSenderId()).isEqualTo(me);
        assertThat(saved.getValue().getReceiverId()).isEqualTo(other);
        assertThat(saved.getValue().isPending()).isTrue();
        assertThat(social.followRepository.exists(me, other)).isFalse();
        // Hasta que la acepte no le sigue, tampoco en el grafo
        assertThat(social.outboxEvents).isEmpty();
        verify(events).publishEvent(NotificationRequest.fromUser(NotificationType.FOLLOW_REQUEST, other, me)
                .with(NotificationRequest.DATA_REQUEST_ID, requestId.toString()));
    }

    @Test
    void requestingTwiceIsConflict() {
        when(users.isPrivate(other)).thenReturn(true);
        when(requests.findPending(me, other)).thenReturn(Optional.of(pending(UUID.randomUUID(), me, other)));

        assertThatThrownBy(() -> service.follow(follow(me, other)))
                .isInstanceOf(SocialRelationConflictException.class);
    }

    @Test
    void followingTwiceIsConflict() {
        service.follow(follow(me, other));

        assertThatThrownBy(() -> service.follow(follow(me, other)))
                .isInstanceOf(SocialRelationConflictException.class);
    }

    @Test
    void cannotFollowYourself() {
        assertThatThrownBy(() -> service.follow(follow(me, me))).isInstanceOf(InvalidUserDataException.class);
    }

    @Test
    void cannotFollowInactiveOrBlockingUser() {
        when(users.findById(other)).thenReturn(Optional.of(user(other, UserStatus.SUSPENDED)));
        assertThatThrownBy(() -> service.follow(follow(me, other))).isInstanceOf(UserNotFoundException.class);

        UUID third = UUID.randomUUID();
        when(socialGraph.isBlockedEitherWay(me, third)).thenReturn(true);
        assertThatThrownBy(() -> service.follow(follow(me, third))).isInstanceOf(UserNotFoundException.class);
    }

    @Test
    void unfollowBreaksTheFriendship() {
        service.follow(follow(me, other));
        service.follow(follow(other, me));

        social.outboxEvents.clear();

        service.unfollow(follow(me, other));

        assertThat(social.outboxTypes()).containsExactly(OutboxEventType.FOLLOW_REMOVED,
                OutboxEventType.FRIEND_REMOVED);
        assertThat(social.areFriends(me, other)).isFalse();
        assertThat(social.followRepository.exists(other, me)).isTrue(); // el otro me sigue siguiendo
    }

    @Test
    void unfollowWhenNotFollowingIs404() {
        assertThatThrownBy(() -> service.unfollow(follow(me, other)))
                .isInstanceOf(SocialRelationNotFoundException.class);
    }

    @Test
    void removeFollowerBreaksTheirFollowAndTheFriendship() {
        service.follow(follow(me, other));
        service.follow(follow(other, me));

        service.removeFollower(follow(me, other));

        assertThat(social.followRepository.exists(other, me)).isFalse();
        assertThat(social.followRepository.exists(me, other)).isTrue();
        assertThat(social.areFriends(me, other)).isFalse();
        assertThatThrownBy(() -> service.removeFollower(follow(me, other)))
                .isInstanceOf(SocialRelationNotFoundException.class);
    }

    @Test
    void statsCountsBothDirections() {
        UUID third = UUID.randomUUID();
        service.follow(follow(other, me));
        service.follow(follow(third, me));
        service.follow(follow(me, other));

        assertThat(service.stats(follow(me, me))).isEqualTo(new FollowStats(2, 1));
        assertThat(service.stats(follow(other, me))).isEqualTo(new FollowStats(2, 1));
    }

    @Test
    void statsOfABlockedOrMissingUserAre404() {
        when(socialGraph.isBlockedEitherWay(me, other)).thenReturn(true);
        assertThatThrownBy(() -> service.stats(follow(me, other))).isInstanceOf(UserNotFoundException.class);

        UUID missing = UUID.randomUUID();
        when(users.findById(missing)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.stats(follow(me, missing))).isInstanceOf(UserNotFoundException.class);
    }

    @Test
    void everyChangeTakesThePairLockFirst() {
        service.follow(follow(me, other));
        service.unfollow(follow(me, other));
        service.follow(follow(other, me));
        service.removeFollower(follow(me, other));

        assertThat(social.locks).hasSize(4).containsOnly(InMemorySocial.pairLock(me, other));
    }

    @Test
    void followingAnAccountThatWentPublicAcceptsTheOldRequest() {
        // Era privada cuando se pidió; ahora es pública
        FollowRequest old = pending(UUID.randomUUID(), me, other);
        when(requests.findPending(me, other)).thenReturn(Optional.of(old));

        assertThat(service.follow(follow(me, other))).isEqualTo(FollowOutcome.FOLLOWING);

        verify(requests).save(old);
        assertThat(old.getStatus()).isEqualTo(FollowRequestStatus.ACCEPTED);
        assertThat(old.getRespondedAt()).isEqualTo(NOW);
        assertThat(social.followRepository.exists(me, other)).isTrue();
    }
}
