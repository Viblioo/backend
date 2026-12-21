package com.revibe.backend.infrastructure.adapters.input.rest;

import com.revibe.backend.application.ports.input.expense.CreateExpenseCommand;
import com.revibe.backend.application.ports.input.expense.CreateExpenseUseCase;
import com.revibe.backend.application.ports.input.expense.DeleteExpenseCommand;
import com.revibe.backend.application.ports.input.expense.DeleteExpenseUseCase;
import com.revibe.backend.application.ports.input.expense.GetBalancesQuery;
import com.revibe.backend.application.ports.input.expense.GetBalancesUseCase;
import com.revibe.backend.application.ports.input.expense.ListExpensesQuery;
import com.revibe.backend.application.ports.input.expense.ListExpensesUseCase;
import com.revibe.backend.application.ports.input.expense.UpdateExpenseCommand;
import com.revibe.backend.application.ports.input.expense.UpdateExpenseUseCase;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.BalanceSummaryResponse;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.CreateExpenseRequest;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.ExpenseResponse;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.UpdateExpenseRequest;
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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Tricount", description = "Gastos compartidos de un evento y balances")
@RestController
@RequestMapping("/api/v1/events/{eventId}")
@RequiredArgsConstructor
public class ExpenseController {

    private final ListExpensesUseCase listExpensesUseCase;
    private final CreateExpenseUseCase createExpenseUseCase;
    private final UpdateExpenseUseCase updateExpenseUseCase;
    private final DeleteExpenseUseCase deleteExpenseUseCase;
    private final GetBalancesUseCase getBalancesUseCase;

    @Operation(summary = "Listar gastos", description = "Gastos sin borrar, del más reciente al más antiguo. Solo participantes aceptados.")
    @ApiResponse(responseCode = "200", description = "Los gastos")
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @ApiResponse(responseCode = "403", description = "No participas en el evento", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "404", description = "El evento no existe", content = @Content(mediaType = "application/problem+json"))
    @GetMapping("/expenses")
    public ResponseEntity<List<ExpenseResponse>> list(@PathVariable
    UUID eventId,
            @Parameter(hidden = true) @AuthenticationPrincipal
            UUID userId) {
        var views = listExpensesUseCase.list(new ListExpensesQuery(eventId, userId));
        return ResponseEntity
                .ok(views.stream().map(v -> ExpenseResponse.from(v.expense(), v.currency(), v.canEdit())).toList());
    }

    @Operation(summary = "Añadir gasto", description = "EQUAL reparte a partes iguales entre participantIds (o entre todos los aceptados); EXACT usa shares. Con el mismo clientRequestId devuelve el que ya existe (200).")
    @ApiResponse(responseCode = "201", description = "Gasto creado")
    @ApiResponse(responseCode = "200", description = "Reintento: el gasto ya existía")
    @ApiResponse(responseCode = "400", description = "Datos o reparto no válidos", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @ApiResponse(responseCode = "403", description = "No participas en el evento", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "404", description = "El evento no existe", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "409", description = "Evento cancelado o clientRequestId en conflicto", content = @Content(mediaType = "application/problem+json"))
    @PostMapping("/expenses")
    public ResponseEntity<ExpenseResponse> create(@PathVariable
    UUID eventId, @Valid @RequestBody
    CreateExpenseRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal
            UUID userId) {
        var result = createExpenseUseCase.create(new CreateExpenseCommand(eventId, userId, request.clientRequestId(),
                request.description(), request.amountCents(), request.payerId(), request.spentAt(),
                request.splitTypeValue(), request.participantIds(), request.domainShares()));
        return ResponseEntity.status(result.created() ? HttpStatus.CREATED : HttpStatus.OK)
                .body(ExpenseResponse.from(result.expense(), result.currency(), true));
    }

    @Operation(summary = "Editar gasto", description = "Sustituye el gasto entero. Solo quien lo creó, quien lo pagó o un organizador.")
    @ApiResponse(responseCode = "200", description = "Gasto editado")
    @ApiResponse(responseCode = "400", description = "Datos o reparto no válidos", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @ApiResponse(responseCode = "403", description = "No participas o no puedes editar este gasto", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "404", description = "El evento o el gasto no existen", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "409", description = "Evento cancelado", content = @Content(mediaType = "application/problem+json"))
    @PutMapping("/expenses/{expenseId}")
    public ResponseEntity<ExpenseResponse> update(@PathVariable
    UUID eventId, @PathVariable
    UUID expenseId, @Valid @RequestBody
    UpdateExpenseRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal
            UUID userId) {
        var view = updateExpenseUseCase.update(new UpdateExpenseCommand(eventId, expenseId, userId,
                request.description(), request.amountCents(), request.payerId(), request.spentAt(),
                request.splitTypeValue(), request.participantIds(), request.domainShares()));
        return ResponseEntity.ok(ExpenseResponse.from(view.expense(), view.currency(), view.canEdit()));
    }

    @Operation(summary = "Borrar gasto", description = "Borrado suave. Solo quien lo creó, quien lo pagó o un organizador.")
    @ApiResponse(responseCode = "204", description = "Gasto borrado")
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @ApiResponse(responseCode = "403", description = "No participas o no puedes borrar este gasto", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "404", description = "El evento o el gasto no existen", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "409", description = "Evento cancelado", content = @Content(mediaType = "application/problem+json"))
    @DeleteMapping("/expenses/{expenseId}")
    public ResponseEntity<Void> delete(@PathVariable
    UUID eventId, @PathVariable
    UUID expenseId,
            @Parameter(hidden = true) @AuthenticationPrincipal
            UUID userId) {
        deleteExpenseUseCase.delete(new DeleteExpenseCommand(eventId, expenseId, userId));
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Balances", description = "Bote, media, tu balance, el de cada uno (también quien ya no está), transferencias sugeridas y pagos pendientes.")
    @ApiResponse(responseCode = "200", description = "Los balances")
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @ApiResponse(responseCode = "403", description = "No participas en el evento", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "404", description = "El evento no existe", content = @Content(mediaType = "application/problem+json"))
    @GetMapping("/balances")
    public ResponseEntity<BalanceSummaryResponse> balances(@PathVariable
    UUID eventId,
            @Parameter(hidden = true) @AuthenticationPrincipal
            UUID userId) {
        return ResponseEntity
                .ok(BalanceSummaryResponse.from(getBalancesUseCase.get(new GetBalancesQuery(eventId, userId))));
    }
}
