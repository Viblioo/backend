package com.revibe.backend.application.service.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.revibe.backend.application.event.NotificationRequest;
import com.revibe.backend.application.ports.output.event.EventRepositoryPort;
import com.revibe.backend.application.ports.output.notification.ChatRecipientsPort;
import com.revibe.backend.application.ports.output.notification.NotificationRepositoryPort;
import com.revibe.backend.application.ports.output.notification.PushMessage;
import com.revibe.backend.application.ports.output.notification.StoredNotification;
import com.revibe.backend.application.ports.output.social.SocialGraphPort;
import com.revibe.backend.application.ports.output.user.PublicUser;
import com.revibe.backend.application.ports.output.user.UserQueryPort;
import com.revibe.backend.domain.model.ChatMessage;
import com.revibe.backend.domain.model.Event;
import com.revibe.backend.domain.model.EventStatus;
import com.revibe.backend.domain.model.EventVisibility;
import com.revibe.backend.domain.model.NotificationEntityType;
import com.revibe.backend.domain.model.NotificationType;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class DeliverNotificationServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-16T10:00:00Z");

    private final UUID ana = UUID.randomUUID();
    private final UUID luis = UUID.randomUUID();
    private final UUID photo = UUID.randomUUID();

    @Mock
    private NotificationRepositoryPort notifications;
    @Mock
    private ChatRecipientsPort chatRecipients;
    @Mock
    private EventRepositoryPort eventRepository;
    @Mock
    private UserQueryPort userQuery;
    @Mock
    private SocialGraphPort socialGraph;
    @Mock
    private PushDispatcher push;

    private DeliverNotificationService service;

    @BeforeEach
    void setUp() {
        service = new DeliverNotificationService(notifications, chatRecipients, eventRepository, userQuery,
                socialGraph, push, Clock.fixed(NOW, ZoneOffset.UTC));
        lenient().when(userQuery.findActive(ana)).thenReturn(Optional.of(user(ana, "ana")));
        lenient().when(userQuery.findActive(luis)).thenReturn(Optional.of(user(luis, "luis")));
    }

    private static PublicUser user(UUID id, String username) {
        return new PublicUser(id, username, "Nombre", null, null, null, false);
    }

    private NotificationRequest like() {
        return NotificationRequest.of(NotificationType.PHOTO_LIKE, ana, luis, NotificationEntityType.PHOTO, photo);
    }

    private PushMessage sentPush(String prefKey) {
        var message = ArgumentCaptor.forClass(PushMessage.class);
        verify(push).send(eq(List.of(ana)), eq(prefKey), message.capture());
        return message.getValue();
    }

    @Test
    void storesAndPushesWithThePreferenceOfTheType() {
        when(notifications.saveOrGroup(like(), NOW)).thenReturn(new StoredNotification(UUID.randomUUID(), 1, false));

        service.deliver(like());

        PushMessage message = sentPush("photo_like");
        assertThat(message.body()).isEqualTo("A luis le gusta tu foto");
        assertThat(message.data()).containsEntry("type", "photo_like").containsEntry("entityId", photo.toString());
    }

    @Test
    void groupedPushSaysHowManyMore() {
        when(notifications.saveOrGroup(any(), any())).thenReturn(new StoredNotification(UUID.randomUUID(), 4, false));

        service.deliver(like());

        assertThat(sentPush("photo_like").body()).isEqualTo("A luis y 3 más les gusta tu foto");
    }

    @Test
    void togglingTheSameThingDoesNotPushAgain() {
        when(notifications.saveOrGroup(any(), any())).thenReturn(new StoredNotification(UUID.randomUUID(), 1, true));

        service.deliver(like());
        service.deliver(NotificationRequest.fromUser(NotificationType.FOLLOW, ana, luis));
        verifyNoInteractions(push);

        // Comentar dos veces sí: son dos comentarios distintos
        service.deliver(NotificationRequest.of(NotificationType.PHOTO_COMMENT, ana, luis,
                NotificationEntityType.PHOTO, photo));
        sentPush("photo_comment");
    }

    @Test
    void neverToYourselfNorWithABlockNorInactive() {
        service.deliver(NotificationRequest.of(NotificationType.PHOTO_LIKE, ana, ana, NotificationEntityType.PHOTO,
                photo));

        when(socialGraph.isBlockedEitherWay(ana, luis)).thenReturn(true);
        service.deliver(like());

        UUID gone = UUID.randomUUID();
        service.deliver(NotificationRequest.fromUser(NotificationType.FOLLOW, ana, gone));
        service.deliver(NotificationRequest.fromUser(NotificationType.FOLLOW, gone, ana));

        verifyNoInteractions(notifications, push);
    }

    @Test
    void worksWithoutActor() {
        var request = NotificationRequest
                .of(NotificationType.ALBUM_REVEALED, ana, null, NotificationEntityType.EVENT, UUID.randomUUID())
                .with(NotificationRequest.DATA_EVENT_TITLE, "Rooftop");
        when(notifications.saveOrGroup(request, NOW)).thenReturn(new StoredNotification(UUID.randomUUID(), 0, false));

        service.deliver(request);

        assertThat(sentPush("album_revealed").body()).isEqualTo("Ya puedes ver las fotos de Rooftop");
    }

    @Test
    void everyTypeHasTextsAndAReplaceKeyThatFitsInApns() {
        for (NotificationType type : NotificationType.values()) {
            var request = NotificationRequest.of(type, ana, luis, NotificationEntityType.EVENT, photo);
            PushMessage message = PushTexts.of(request, user(luis, "luis"),
                    new StoredNotification(UUID.randomUUID(), 1, false));
            assertThat(message.title()).isNotBlank();
            assertThat(message.body()).isNotBlank();
            assertThat(message.replaceKey()).hasSizeLessThanOrEqualTo(64);
        }
    }

    @Test
    void chatMessageIsOnlyPush() {
        UUID eventId = UUID.randomUUID();
        var message = ChatMessage.text(UUID.randomUUID(), eventId, luis, "😀".repeat(300), UUID.randomUUID(), NOW);
        when(chatRecipients.findChatRecipients(eventId, luis, NOW)).thenReturn(List.of(ana));
        when(eventRepository.findById(eventId)).thenReturn(Optional.of(event(eventId)));

        service.deliverChatMessage(message);

        PushMessage sent = sentPush("chat");
        assertThat(sent.title()).isEqualTo("Rooftop");
        assertThat(sent.body()).isEqualTo("luis: " + "😀".repeat(200) + "…");
        assertThat(sent.replaceKey()).isNull();
        assertThat(sent.toString()).doesNotContain("😀");
        verifyNoInteractions(notifications);
    }

    @Test
    void systemChatMessagesDoNotPush() {
        service.deliverChatMessage(ChatMessage.system(UUID.randomUUID(), UUID.randomUUID(), "{}", NOW));

        verifyNoInteractions(chatRecipients, push);
    }

    @Test
    void chatWithEverybodyMutedDoesNothing() {
        UUID eventId = UUID.randomUUID();
        when(chatRecipients.findChatRecipients(eventId, luis, NOW)).thenReturn(List.of());

        service.deliverChatMessage(
                ChatMessage.text(UUID.randomUUID(), eventId, luis, "hola", UUID.randomUUID(), NOW));

        verify(push, never()).send(any(), any(), any());
    }

    private Event event(UUID id) {
        return new Event(id, luis, "Rooftop", null, (short) 1, null, null, null, NOW, NOW.plusSeconds(3600),
                EventVisibility.PUBLIC, null, null, "EUR", EventStatus.ACTIVE, NOW, NOW);
    }
}
