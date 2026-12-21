package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import com.revibe.backend.domain.model.ChatMessage;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record SendChatMessageRequest(

        @NotNull // lo genera la app; si reintenta el envío, manda el mismo y no se duplica
        UUID clientMessageId,

        @NotBlank @Size(max = ChatMessage.MAX_BODY_LENGTH)
        String body

) {
}
