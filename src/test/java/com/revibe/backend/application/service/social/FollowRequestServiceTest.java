package com.revibe.backend.application.service.social;

import static com.revibe.backend.application.service.social.FollowServiceTest.CLOCK;
import static com.revibe.backend.application.service.social.FollowServiceTest.NOW;
import static com.revibe.backend.application.service.social.FollowServiceTest.pending;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.revibe.backend.application.event.NotificationRequest;
import com.revibe.backend.application.ports.input.social.CancelFollowRequestCommand;
import com.revibe.backend.application.ports.input.social.RespondFollowRequestCommand;
import com.revibe.backend.application.ports.output.social.FollowRequestRepositoryPort;
import com.revibe.backend.domain.exception.SocialRelationConflictException;
import com.revibe.backend.domain.exception.SocialRelationNotFoundException;
import com.revibe.backend.domain.model.Follow;
import com.revibe.backend.domain.model.FollowRequest;
import com.revibe.backend.domain.model.FollowRequestStatus;
import com.revibe.backend.domain.model.NotificationType;
import com.revibe.backend.domain.model.OutboxEventType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

@ExtendWith(MockitoExtension.class)
class FollowRequestServiceTest {

    @Mock
    FollowRequestRepositoryPort requests;
    @Mock
    ApplicationEventPublisher events;

    InMemorySocial social;
    FollowRequestService service;
    final UUID me = UUID.randomUUID(); // cuenta privada que recibe la solicitud
    final UUID other = UUID.randomUUID();
    final UUID requestId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        social = new InMemorySocial();
        service = new FollowRequestService(requests, social.followGraph, social.lock, events, CLOCK);
        lenient().when(requests.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    void requestFromOtherToMe() {
        when(requests.findById(requestId)).thenReturn(Optional.of(pending(requestId, other, me)));
    }

    @Test
    void acceptingCreatesTheFollow() {
        requestFromOtherToMe();

        FollowRequest result = service.accept(new RespondFollowRequestCommand(me, requestId));

        assertThat(result.getStatus()).isEqualTo(FollowRequestStatus.ACCEPTED);
        assertThat(result.getRespondedAt()).isEqualTo(NOW);
        assertThat(social.followRepository.exists(other, me)).isTrue();
        assertThat(social.areFriends(me, other)).isFalse();
        // Al aceptar es cuando pasa a seguirle también en el grafo
        assertThat(social.outboxTypes()).containsExactly(OutboxEventType.FOLLOW_ADDED);
        verify(events).publishEvent(NotificationRequest.fromUser(NotificationType.FOLLOW_ACCEPTED, other, me));
    }

    @Test
    void acceptingWhenIAlreadyFollowThemMakesUsFriends() {
        social.followRepository.save(Follow.of(me, other));
        requestFromOtherToMe();

        service.accept(new RespondFollowRequestCommand(me, requestId));

        assertThat(social.areFriends(me, other)).isTrue();
        assertThat(social.outboxTypes()).containsExactly(OutboxEventType.FOLLOW_ADDED, OutboxEventType.FRIEND_ADDED);
    }

    @Test
    void senderCannotAcceptTheirOwnRequest() {
        requestFromOtherToMe();

        assertThatThrownBy(() -> service.accept(new RespondFollowRequestCommand(other, requestId)))
                .isInstanceOf(SocialRelationNotFoundException.class);
        assertThat(social.follows).isEmpty();
    }

    @Test
    void acceptingAnAnsweredRequestIsConflict() {
        when(requests.findById(requestId)).thenReturn(
                Optional.of(new FollowRequest(requestId, other, me, FollowRequestStatus.REJECTED, NOW, NOW)));

        assertThatThrownBy(() -> service.accept(new RespondFollowRequestCommand(me, requestId)))
                .isInstanceOf(SocialRelationConflictException.class);
    }

    @Test
    void rejectingDoesNotFollow() {
        requestFromOtherToMe();

        assertThat(service.reject(new RespondFollowRequestCommand(me, requestId)).getStatus())
                .isEqualTo(FollowRequestStatus.REJECTED);
        assertThat(social.follows).isEmpty();
        assertThat(social.outboxEvents).isEmpty();
    }

    @Test
    void senderCannotRejectTheirOwnRequest() {
        requestFromOtherToMe();

        assertThatThrownBy(() -> service.reject(new RespondFollowRequestCommand(other, requestId)))
                .isInstanceOf(SocialRelationNotFoundException.class);
    }

    @Test
    void onlyTheSenderCanCancel() {
        requestFromOtherToMe();

        // El receptor no cancela: acepta o rechaza
        assertThatThrownBy(() -> service.cancel(new CancelFollowRequestCommand(me, requestId)))
                .isInstanceOf(SocialRelationNotFoundException.class);
        assertThat(service.cancel(new CancelFollowRequestCommand(other, requestId)).getStatus())
                .isEqualTo(FollowRequestStatus.CANCELLED);
    }

    @Test
    void unknownRequestIs404() {
        when(requests.findById(requestId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.reject(new RespondFollowRequestCommand(me, requestId)))
                .isInstanceOf(SocialRelationNotFoundException.class);
    }

    @Test
    void transitionsLockThePairBeforeReadingTheRequest() {
        // Al leer la solicitud el candado ya tiene que estar cogido
        when(requests.findById(requestId)).thenAnswer(inv -> {
            assertThat(social.locks).isNotEmpty().last().isEqualTo("request:" + requestId);
            return Optional.of(pending(requestId, other, me));
        });

        service.accept(new RespondFollowRequestCommand(me, requestId));
        service.cancel(new CancelFollowRequestCommand(other, requestId));
        assertThat(social.locks).hasSize(2);
    }

    @Test
    void acceptAllReceivedAcceptsEveryPendingRequest() {
        UUID third = UUID.randomUUID();
        FollowRequest fromOther = pending(UUID.randomUUID(), other, me);
        FollowRequest fromThird = pending(UUID.randomUUID(), third, me);
        when(requests.findPendingSenderIds(me)).thenReturn(List.of(other, third));
        when(requests.findPending(other, me)).thenReturn(Optional.of(fromOther));
        when(requests.findPending(third, me)).thenReturn(Optional.of(fromThird));

        service.acceptAllReceived(me);

        assertThat(fromOther.getStatus()).isEqualTo(FollowRequestStatus.ACCEPTED);
        assertThat(fromThird.getStatus()).isEqualTo(FollowRequestStatus.ACCEPTED);
        assertThat(social.followRepository.exists(other, me)).isTrue();
        assertThat(social.followRepository.exists(third, me)).isTrue();
        assertThat(social.locks).containsExactly(InMemorySocial.pairLock(other, me),
                InMemorySocial.pairLock(third, me));
    }

    @Test
    void acceptAllSkipsRequestsAnsweredWhileWaitingForTheLock() {
        // El id salió en la lista, pero al leer con el candado ya no está pendiente (se canceló o hubo un bloqueo)
        when(requests.findPendingSenderIds(me)).thenReturn(List.of(other));
        when(requests.findPending(other, me)).thenReturn(Optional.empty());

        service.acceptAllReceived(me);

        assertThat(social.follows).isEmpty();
        assertThat(social.outboxEvents).isEmpty();
    }
}
