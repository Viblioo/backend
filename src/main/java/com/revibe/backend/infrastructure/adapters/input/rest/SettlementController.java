package com.revibe.backend.infrastructure.adapters.input.rest;

import com.revibe.backend.application.ports.input.settlement.CancelSettlementCommand;
import com.revibe.backend.application.ports.input.settlement.CancelSettlementUseCase;
import com.revibe.backend.application.ports.input.settlement.ConfirmSettlementCommand;
import com.revibe.backend.application.ports.input.settlement.ConfirmSettlementUseCase;
import com.revibe.backend.application.ports.input.settlement.CreateSettlementCommand;
import com.revibe.backend.application.ports.input.settlement.CreateSettlementUseCase;
import com.revibe.backend.application.ports.input.settlement.ListSettlementsQuery;
import com.revibe.backend.application.ports.input.settlement.ListSettlementsUseCase;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.CreateSettlementRequest;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.SettlementResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Tricount", description = "Gastos compartidos de un evento y balances")
@RestController
@RequestMapping("/api/v1/events/{eventId}/settlements")
@RequiredArgsConstructor
public class SettlementController {

    private final ListSettlementsUseCase listSettlementsUseCase;
    private final CreateSettlementUseCase createSettlementUseCase;
    private final ConfirmSettlementUseCase confirmSettlementUseCase;
    private final CancelSettlementUseCase cancelSettlementUseCase;

    @Operation(summary = "Listar pagos", description = "Pagos entre participantes (pendientes y confirmados), el más nuevo primero.")
    @ApiResponse(responseCode = "200", description = "Los pagos")
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @ApiResponse(responseCode = "403", description = "No participas en el evento", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "404", description = "El evento no existe", content = @Content(mediaType = "application/problem+json"))
    @GetMapping
    public ResponseEntity<List<SettlementResponse>> list(@PathVariable
    UUID eventId,
            @Parameter(hidden = true) @AuthenticationPrincipal
            UUID userId) {
        var views = listSettlementsUseCase.list(new ListSettlementsQuery(eventId, userId));
        return ResponseEntity
                .ok(views.stream().map(v -> SettlementResponse.from(v.settlement(), v.currency())).toList());
    }

    @Operation(summary = "Registrar pago", description = "Si lo registra quien paga queda PENDING hasta que quien cobra lo confirme; si lo registra quien cobra queda CONFIRMED. Con el mismo clientRequestId devuelve el que ya existe (200).")
    @ApiResponse(responseCode = "201", description = "Pago registrado")
    @ApiResponse(responseCode = "200", description = "Reintento: el pago ya existía")
    @ApiResponse(responseCode = "400", description = "Datos no válidos", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @ApiResponse(responseCode = "403", description = "No participas o no eres ni quien paga ni quien cobra", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "404", description = "El evento no existe", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "409", description = "clientRequestId en conflicto", content = @Content(mediaType = "application/problem+json"))
    @PostMapping
    public ResponseEntity<SettlementResponse> create(@PathVariable
    UUID eventId, @Valid @RequestBody
    CreateSettlementRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal
            UUID userId) {
        var result = createSettlementUseCase.create(new CreateSettlementCommand(eventId, userId,
                request.clientRequestId(), request.fromUserId(), request.toUserId(), request.amountCents()));
        return ResponseEntity.status(result.created() ? HttpStatus.CREATED : HttpStatus.OK)
                .body(SettlementResponse.from(result.settlement(), result.currency()));
    }

    @Operation(summary = "Confirmar pago", description = "Quien cobra confirma que ha recibido el dinero. Desde ese momento cuenta en el balance.")
    @ApiResponse(responseCode = "200", description = "Pago confirmado")
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @ApiResponse(responseCode = "403", description = "No eres quien cobra", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "404", description = "El evento o el pago no existen", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "409", description = "Ya estaba confirmado", content = @Content(mediaType = "application/problem+json"))
    @PostMapping("/{settlementId}/confirm")
    public ResponseEntity<SettlementResponse> confirm(@PathVariable
    UUID eventId, @PathVariable
    UUID settlementId,
            @Parameter(hidden = true) @AuthenticationPrincipal
            UUID userId) {
        var view = confirmSettlementUseCase.confirm(new ConfirmSettlementCommand(eventId, settlementId, userId));
        return ResponseEntity.ok(SettlementResponse.from(view.settlement(), view.currency()));
    }

    @Operation(summary = "Cancelar o rechazar pago", description = "Solo pagos pendientes: quien paga lo cancela, quien cobra lo rechaza.")
    @ApiResponse(responseCode = "204", description = "Pago eliminado")
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @ApiResponse(responseCode = "403", description = "No eres ni quien paga ni quien cobra", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "404", description = "El evento o el pago no existen", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "409", description = "Ya estaba confirmado", content = @Content(mediaType = "application/problem+json"))
    @DeleteMapping("/{settlementId}")
    public ResponseEntity<Void> cancel(@PathVariable
    UUID eventId, @PathVariable
    UUID settlementId,
            @Parameter(hidden = true) @AuthenticationPrincipal
            UUID userId) {
        cancelSettlementUseCase.cancel(new CancelSettlementCommand(eventId, settlementId, userId));
        return ResponseEntity.noContent().build();
    }
}
