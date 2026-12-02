package com.revibe.backend.infrastructure.adapters.output.persistence.postgres.converter;

import com.revibe.backend.domain.model.ChatMessageType;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.util.Locale;

/**
 * ChatMessageType.TEXT en Java <-> 'text' en la columna event_message.type.
 */
@Converter
public class ChatMessageTypeConverter implements AttributeConverter<ChatMessageType, String> {

    @Override
    public String convertToDatabaseColumn(ChatMessageType type) {
        return type == null ? null : type.name().toLowerCase(Locale.ROOT);
    }

    @Override
    public ChatMessageType convertToEntityAttribute(String value) {
        return value == null ? null : ChatMessageType.valueOf(value.toUpperCase(Locale.ROOT));
    }
}
