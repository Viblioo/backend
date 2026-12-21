package com.revibe.backend.infrastructure.adapters.output.persistence.postgres;

import com.revibe.backend.application.ports.output.chat.ChatMessageRepositoryPort;
import com.revibe.backend.domain.model.ChatMessage;
import com.revibe.backend.infrastructure.adapters.output.persistence.postgres.converter.ChatMessageTypeConverter;
import com.revibe.backend.infrastructure.adapters.output.persistence.postgres.mapper.ChatMessagePersistenceMapper;
import com.revibe.backend.infrastructure.adapters.output.persistence.postgres.repository.ChatMessageJpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ChatMessagePersistenceAdapter implements ChatMessageRepositoryPort {

    // La consulta nativa no pasa por el @Convert de la entidad: el tipo se convierte a mano
    private static final ChatMessageTypeConverter TYPE_CONVERTER = new ChatMessageTypeConverter();

    private final ChatMessageJpaRepository jpaRepository;
    private final ChatMessagePersistenceMapper mapper;

    @Override
    public boolean insertIfAbsent(ChatMessage message) {
        int inserted = jpaRepository.insertIfAbsent(message.getId(), message.getEventId(), message.getSenderId(),
                TYPE_CONVERTER.convertToDatabaseColumn(message.getMessageType()), message.getBody(),
                message.getPayload(), message.getClientMessageId(), message.getCreatedAt());
        return inserted > 0;
    }

    @Override
    public Optional<ChatMessage> findBySenderAndClientMessageId(UUID senderId, UUID clientMessageId) {
        return jpaRepository.findBySenderIdAndClientMessageId(senderId, clientMessageId).map(mapper::toDomain);
    }

    @Override
    public Optional<ChatMessage> findByIdAndEvent(UUID messageId, UUID eventId) {
        return jpaRepository.findByIdAndEventId(messageId, eventId).map(mapper::toDomain);
    }

    @Override
    public List<ChatMessage> findLatest(UUID eventId, int limit) {
        return jpaRepository.findLatest(eventId, limit).stream().map(mapper::toDomain).toList();
    }

    @Override
    public List<ChatMessage> findBefore(UUID eventId, UUID beforeId, int limit) {
        return jpaRepository.findBefore(eventId, beforeId, limit).stream().map(mapper::toDomain).toList();
    }

    @Override
    public List<ChatMessage> findAfter(UUID eventId, UUID afterId, int limit) {
        return jpaRepository.findAfter(eventId, afterId, limit).stream().map(mapper::toDomain).toList();
    }
}
