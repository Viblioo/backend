package com.revibe.backend.application.ports.input.chat;

public interface SendChatMessageUseCase {
    SendChatMessageResult send(SendChatMessageCommand command);
}
