package com.revibe.backend.infrastructure.adapters.input.rest;

import com.revibe.backend.application.ports.input.chat.GetChatMessagesQuery;
import com.revibe.backend.application.ports.input.chat.GetChatMessagesUseCase;
import com.revibe.backend.application.ports.input.chat.MarkChatReadCommand;
import com.revibe.backend.application.ports.input.chat.MarkChatReadUseCase;
import com.revibe.backend.application.ports.input.chat.SendChatMessageCommand;
import com.revibe.backend.application.ports.input.chat.SendChatMessageUseCase;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.ChatMessagePageResponse;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.ChatMessageResponse;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.MarkChatReadRequest;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.MarkChatReadResponse;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.SendChatMessageRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Chat", description = "Chat de los participantes de un evento. Se envía por REST y se recibe en tiempo real por WebSocket")
@RestController
@RequestMapping("/api/v1/events/{eventId}/messages")
@RequiredArgsConstructor
public class ChatController {

    private final SendChatMessageUseCase sendChatMessageUseCase;
    private final GetChatMessagesUseCase getChatMessagesUseCase;
    private final MarkChatReadUseCase markChatReadUseCase;

    @Operation(summary = "Enviar mensaje", description = "Envía un mensaje de texto al chat del evento. Si se reintenta con el mismo clientMessageId, devuelve el mensaje ya guardado sin duplicarlo.")
    @ApiResponse(responseCode = "201", description = "Mensaje enviado")
    @ApiResponse(responseCode = "200", description = "Reintento: el mensaje ya estaba enviado")
    @ApiResponse(responseCode = "400", description = "Mensaje vacío o demasiado largo", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @ApiResponse(responseCode = "403", description = "No participas en el evento", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "404", description = "El evento no existe", content = @Content(mediaType = "application/problem+json"))
    @PostMapping
    public ResponseEntity<ChatMessageResponse> send(@PathVariable
    UUID eventId, @Valid @RequestBody
    SendChatMessageRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal
            UUID userId) {
        var result = sendChatMessageUseCase
                .send(new SendChatMessageCommand(eventId, userId, request.body(), request.clientMessageId()));

        return ResponseEntity.status(result.created() ? HttpStatus.CREATED : HttpStatus.OK)
                .body(ChatMessageResponse.from(result.message()));
    }

    @Operation(summary = "Leer mensajes", description = "Sin cursor, los últimos mensajes (del más nuevo al más viejo). Con before, los anteriores a ese mensaje (mismo orden). Con after, los posteriores (del más viejo al más nuevo), para ponerse al día al reconectar.")
    @ApiResponse(responseCode = "200", description = "Una página de mensajes")
    @ApiResponse(responseCode = "400", description = "before y after a la vez, o limit no válido", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @ApiResponse(responseCode = "403", description = "No participas en el evento", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "404", description = "El evento no existe", content = @Content(mediaType = "application/problem+json"))
    @GetMapping
    public ResponseEntity<ChatMessagePageResponse> list(@PathVariable
    UUID eventId,
            @Parameter(description = "Id del mensaje: devuelve los anteriores") @RequestParam(required = false)
            UUID before,
            @Parameter(description = "Id del mensaje: devuelve los posteriores") @RequestParam(required = false)
            UUID after,
            @Parameter(description = "Cuántos mensajes (por defecto 30, máximo 100)") @RequestParam(required = false)
            Integer limit,
            @Parameter(hidden = true) @AuthenticationPrincipal
            UUID userId) {
        var page = getChatMessagesUseCase.getMessages(new GetChatMessagesQuery(eventId, userId, before, after, limit));
        return ResponseEntity.ok(ChatMessagePageResponse.from(page));
    }

    @Operation(summary = "Marcar como leído", description = "Guarda hasta qué mensaje ha leído el usuario. Nunca retrocede.")
    @ApiResponse(responseCode = "200", description = "Hasta dónde ha leído el usuario")
    @ApiResponse(responseCode = "400", description = "Falta messageId", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @ApiResponse(responseCode = "403", description = "No participas en el evento", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "404", description = "El evento o el mensaje no existen", content = @Content(mediaType = "application/problem+json"))
    @PutMapping("/read")
    public ResponseEntity<MarkChatReadResponse> markRead(@PathVariable
    UUID eventId, @Valid @RequestBody
    MarkChatReadRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal
            UUID userId) {
        var result = markChatReadUseCase.markRead(new MarkChatReadCommand(eventId, userId, request.messageId()));
        return ResponseEntity.ok(MarkChatReadResponse.from(result));
    }
}
