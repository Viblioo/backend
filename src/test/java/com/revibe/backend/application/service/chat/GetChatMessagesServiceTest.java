package com.revibe.backend.application.service.chat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.revibe.backend.application.ports.input.chat.GetChatMessagesQuery;
import com.revibe.backend.application.ports.output.chat.ChatMessageRepositoryPort;
import com.revibe.backend.domain.exception.ChatNotAvailableException;
import com.revibe.backend.domain.exception.InvalidChatMessageException;
import com.revibe.backend.domain.model.ChatMessage;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class GetChatMessagesServiceTest {

    private static final int DEFAULT_PAGE_SIZE = 30;
    private static final int MAX_PAGE_SIZE = 100;

    private final UUID eventId = UUID.randomUUID();
    private final UUID userId = UUID.randomUUID();
    private final UUID cursor = UUID.randomUUID();

    @Mock
    private ChatAccessChecker accessChecker;
    @Mock
    private ChatMessageRepositoryPort messageRepository;

    private GetChatMessagesService service;

    @BeforeEach
    void setUp() {
        service = new GetChatMessagesService(accessChecker, messageRepository, DEFAULT_PAGE_SIZE, MAX_PAGE_SIZE);
    }

    @Test
    void withoutCursorReturnsTheLatestWithTheDefaultSize() {
        when(messageRepository.findLatest(eventId, DEFAULT_PAGE_SIZE + 1)).thenReturn(messages(3));

        var page = service.getMessages(query(null, null, null));

        assertThat(page.messages()).hasSize(3);
        assertThat(page.hasMore()).isFalse();
        verify(accessChecker).check(eventId, userId);
    }

    @Test
    void beforeLoadsOlderMessages() {
        when(messageRepository.findBefore(eventId, cursor, 11)).thenReturn(messages(2));

        var page = service.getMessages(query(cursor, null, 10));

        assertThat(page.messages()).hasSize(2);
        verify(messageRepository, never()).findLatest(any(), anyInt());
    }

    @Test
    void afterLoadsNewerMessages() {
        when(messageRepository.findAfter(eventId, cursor, 11)).thenReturn(messages(2));

        var page = service.getMessages(query(null, cursor, 10));

        assertThat(page.messages()).hasSize(2);
        verify(messageRepository, never()).findLatest(any(), anyInt());
    }

    @Test
    void extraRowMeansThereAreMorePagesAndIsDropped() {
        List<ChatMessage> rows = messages(11);
        when(messageRepository.findLatest(eventId, 11)).thenReturn(rows);

        var page = service.getMessages(query(null, null, 10));

        assertThat(page.hasMore()).isTrue();
        assertThat(page.messages()).containsExactlyElementsOf(rows.subList(0, 10));
    }

    @Test
    void limitAboveTheMaximumIsCapped() {
        when(messageRepository.findLatest(eventId, MAX_PAGE_SIZE + 1)).thenReturn(List.of());

        service.getMessages(query(null, null, 5000));

        verify(messageRepository).findLatest(eventId, MAX_PAGE_SIZE + 1);
    }

    @Test
    void limitBelowOneIsRejected() {
        assertThatThrownBy(() -> service.getMessages(query(null, null, 0)))
                .isInstanceOfSatisfying(InvalidChatMessageException.class,
                        e -> assertThat(e.getField()).isEqualTo("limit"));
        verifyNoInteractions(messageRepository);
    }

    @Test
    void beforeAndAfterTogetherAreRejected() {
        assertThatThrownBy(() -> service.getMessages(query(cursor, cursor, null)))
                .isInstanceOfSatisfying(InvalidChatMessageException.class,
                        e -> assertThat(e.getField()).isEqualTo("before"));
        verifyNoInteractions(messageRepository);
    }

    @Test
    void userWithoutAccessCannotRead() {
        doThrow(new ChatNotAvailableException()).when(accessChecker).check(eventId, userId);

        assertThatThrownBy(() -> service.getMessages(query(null, null, null)))
                .isInstanceOf(ChatNotAvailableException.class);
        verifyNoInteractions(messageRepository);
    }

    private GetChatMessagesQuery query(UUID before, UUID after, Integer limit) {
        return new GetChatMessagesQuery(eventId, userId, before, after, limit);
    }

    private List<ChatMessage> messages(int count) {
        return IntStream.range(0, count)
                .mapToObj(i -> ChatMessage.text(UUID.randomUUID(), eventId, userId, "m" + i, UUID.randomUUID(),
                        Instant.parse("2026-12-02T10:00:00Z")))
                .toList();
    }
}
