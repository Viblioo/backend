package com.revibe.backend.application.service.chat;

import com.revibe.backend.application.ports.input.chat.MarkChatReadCommand;
import com.revibe.backend.application.ports.input.chat.MarkChatReadResult;
import com.revibe.backend.application.ports.input.chat.MarkChatReadUseCase;
import com.revibe.backend.application.ports.output.chat.ChatMessageRepositoryPort;
import com.revibe.backend.application.ports.output.event.EventParticipantRepositoryPort;
import com.revibe.backend.domain.exception.ChatMessageNotFoundException;
import com.revibe.backend.domain.exception.ChatNotAvailableException;
import com.revibe.backend.domain.model.EventParticipant;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class MarkChatReadService implements MarkChatReadUseCase {

    private final ChatAccessChecker accessChecker;
    private final ChatMessageRepositoryPort messageRepository;
    private final EventParticipantRepositoryPort participantRepository;

    @Override
    @Transactional
    public MarkChatReadResult markRead(MarkChatReadCommand command) {
        accessChecker.check(command.eventId(), command.userId());

        messageRepository.findByIdAndEvent(command.messageId(), command.eventId())
                .orElseThrow(ChatMessageNotFoundException::new);

        // Si otro dispositivo ya marcó más adelante, no cambia nada: el puntero nunca retrocede
        participantRepository.advanceLastRead(command.eventId(), command.userId(), command.messageId());

        EventParticipant participant = participantRepository
                .findByEventAndUser(command.eventId(), command.userId())
                .orElseThrow(ChatNotAvailableException::new);
        return new MarkChatReadResult(command.eventId(), participant.getLastReadMessageId());
    }
}
