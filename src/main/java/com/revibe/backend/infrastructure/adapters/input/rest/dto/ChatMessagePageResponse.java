package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import com.revibe.backend.application.ports.input.chat.ChatMessagePage;
import java.util.List;

/** Una página del chat. hasMore: quedan más mensajes en esa dirección (pedir otra página con before o after). */
public record ChatMessagePageResponse(List<ChatMessageResponse> messages, boolean hasMore) {

    public static ChatMessagePageResponse from(ChatMessagePage page) {
        return new ChatMessagePageResponse(page.messages().stream().map(ChatMessageResponse::from).toList(),
                page.hasMore());
    }
}
