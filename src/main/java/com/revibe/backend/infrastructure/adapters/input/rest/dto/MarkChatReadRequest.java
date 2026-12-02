package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record MarkChatReadRequest(

        @NotNull // último mensaje que el usuario ha visto
        UUID messageId

) {
}
