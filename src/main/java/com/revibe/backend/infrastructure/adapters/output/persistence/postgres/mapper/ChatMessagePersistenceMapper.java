package com.revibe.backend.infrastructure.adapters.output.persistence.postgres.mapper;

import com.revibe.backend.domain.model.ChatMessage;
import com.revibe.backend.infrastructure.adapters.output.persistence.postgres.entity.ChatMessageEntity;
import org.springframework.stereotype.Component;

@Component
public class ChatMessagePersistenceMapper {

    public ChatMessageEntity toEntity(ChatMessage message) {
        ChatMessageEntity entity = new ChatMessageEntity();
        entity.setId(message.getId());
        entity.setEventId(message.getEventId());
        entity.setSenderId(message.getSenderId());
        entity.setType(message.getMessageType()); // enum → enum, el converter hace el resto
        entity.setBody(message.getBody());
        entity.setPayload(message.getPayload());
        entity.setClientMessageId(message.getClientMessageId());
        entity.setCreatedAt(message.getCreatedAt());
        entity.setEditedAt(message.getEditedAt());
        entity.setDeletedAt(message.getDeletedAt());
        return entity;
    }

    public ChatMessage toDomain(ChatMessageEntity entity) {
        return new ChatMessage(
                entity.getId(),
                entity.getEventId(),
                entity.getSenderId(),
                entity.getType(),
                entity.getBody(),
                entity.getPayload(),
                entity.getClientMessageId(),
                entity.getCreatedAt(),
                entity.getEditedAt(),
                entity.getDeletedAt());
    }
}
