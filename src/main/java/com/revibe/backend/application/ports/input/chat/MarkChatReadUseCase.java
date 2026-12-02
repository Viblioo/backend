package com.revibe.backend.application.ports.input.chat;

public interface MarkChatReadUseCase {
    MarkChatReadResult markRead(MarkChatReadCommand command);
}
