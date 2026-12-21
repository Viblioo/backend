package com.revibe.backend.application.ports.input.chat;

import com.revibe.backend.domain.model.ChatMessage;
import java.util.List;

/**
 * Una página del chat. Sin cursor o con before, del más nuevo al más viejo; con after, del más viejo al más nuevo (el
 * cliente los añade en orden al reconectar). hasMore indica si quedan más en esa dirección.
 */
public record ChatMessagePage(List<ChatMessage> messages, boolean hasMore) {

    // Los mensajes son privados del chat: que no salgan en los logs
    @Override
    public String toString() {
        return "ChatMessagePage[size=%d, hasMore=%s]".formatted(messages.size(), hasMore);
    }
}
