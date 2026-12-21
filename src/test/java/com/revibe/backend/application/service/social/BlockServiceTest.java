package com.revibe.backend.application.service.social;

import static com.revibe.backend.application.service.social.FollowServiceTest.CLOCK;
import static com.revibe.backend.application.service.social.FollowServiceTest.pending;
import static com.revibe.backend.application.service.social.FollowServiceTest.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.revibe.backend.application.ports.input.social.SocialTargetCommand;
import com.revibe.backend.application.ports.output.social.FollowRequestRepositoryPort;
import com.revibe.backend.application.ports.output.social.SocialGraphPort;
import com.revibe.backend.application.ports.output.social.UserBlockRepositoryPort;
import com.revibe.backend.application.ports.output.user.UserRepositoryPort;
import com.revibe.backend.domain.exception.InvalidUserDataException;
import com.revibe.backend.domain.exception.UserNotFoundException;
import com.revibe.backend.domain.model.Follow;
import com.revibe.backend.domain.model.FollowRequest;
import com.revibe.backend.domain.model.FollowRequestStatus;
import com.revibe.backend.domain.model.Friendship;
import com.revibe.backend.domain.model.OutboxEventType;
import com.revibe.backend.domain.model.UserBlock;
import com.revibe.backend.domain.model.UserStatus;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class BlockServiceTest {

    @Mock
    UserBlockRepositoryPort blocks;
    @Mock
    FollowRequestRepositoryPort requests;
    @Mock
    UserRepositoryPort users;
    @Mock
    SocialGraphPort socialGraph;

    InMemorySocial social;
    BlockService service;
    final UUID me = UUID.randomUUID();
    final UUID other = UUID.randomUUID();
    SocialTargetCommand command;

    @BeforeEach
    void setUp() {
        social = new InMemorySocial();
        service = new BlockService(blocks, requests, social.followGraph, new SocialTargets(users, socialGraph),
                social.outbox, social.lock, CLOCK);
        command = new SocialTargetCommand(me, other);
    }

    @Test
    void blockBreaksFollowsFriendshipAndPendingRequestsBothWays() {
        // Bloquear funciona aunque el otro esté suspendido: solo tiene que existir
        when(users.findById(other)).thenReturn(Optional.of(user(other, UserStatus.SUSPENDED)));
        social.followRepository.save(Follow.of(me, other));
        social.followRepository.save(Follow.of(other, me));
        social.friendshipRepository.save(Friendship.between(me, other));
        when(requests.findPending(me, other)).thenReturn(Optional.of(pending(UUID.randomUUID(), me, other)));
        when(requests.findPending(other, me)).thenReturn(Optional.of(pending(UUID.randomUUID(), other, me)));

        service.block(command);

        verify(blocks).save(UserBlock.of(me, other));
        assertThat(social.follows).isEmpty();
        assertThat(social.friendships).isEmpty();
        var saved = ArgumentCaptor.forClass(FollowRequest.class);
        verify(requests, times(2)).save(saved.capture());
        assertThat(saved.getAllValues()).extracting(FollowRequest::getStatus)
                .containsOnly(FollowRequestStatus.CANCELLED);
        // La amistad solo se apunta una vez: al quitar el segundo follow ya no existe
        assertThat(social.outboxTypes()).containsExactly(OutboxEventType.USER_BLOCKED,
                OutboxEventType.FOLLOW_REMOVED, OutboxEventType.FRIEND_REMOVED, OutboxEventType.FOLLOW_REMOVED);
        assertThat(social.locks).containsExactly(InMemorySocial.pairLock(me, other));
    }

    @Test
    void blockingTwiceDoesNothing() {
        when(users.findById(other)).thenReturn(Optional.of(user(other, UserStatus.ACTIVE)));
        when(blocks.exists(me, other)).thenReturn(true);
        social.followRepository.save(Follow.of(me, other));

        service.block(command);

        verify(blocks, never()).save(any());
        assertThat(social.follows).hasSize(1);
        assertThat(social.outboxEvents).isEmpty();
    }

    @Test
    void unblockOnlyWritesToTheOutboxIfThereWasABlock() {
        when(blocks.delete(me, other)).thenReturn(false, true);

        service.unblock(command);
        assertThat(social.outboxEvents).isEmpty();

        service.unblock(command);
        assertThat(social.outboxTypes()).containsExactly(OutboxEventType.USER_UNBLOCKED);
    }

    @Test
    void blockingUnknownUserIs404() {
        when(users.findById(other)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.block(command)).isInstanceOf(UserNotFoundException.class);
    }

    @Test
    void cannotBlockYourself() {
        assertThatThrownBy(() -> service.block(new SocialTargetCommand(me, me)))
                .isInstanceOf(InvalidUserDataException.class);
    }
}
