package com.revibe.backend.application.ports.input.chat;

public interface GetChatMessagesUseCase {
    ChatMessagePage getMessages(GetChatMessagesQuery query);
}
