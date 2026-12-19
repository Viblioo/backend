package com.revibe.backend.infrastructure.adapters.input.rest;

import com.revibe.backend.application.ports.input.account.EmailChangeUseCase;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.ChangeEmailRequest;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.ConfirmEmailChangeRequest;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.EmailResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Account", description = "Cuenta: email")
@RestController
@RequestMapping("/api/v1/users/me")
@RequiredArgsConstructor
public class AccountController {

    private final EmailChangeUseCase emailChangeUseCase;

    @Operation(summary = "Pedir cambio de email", description = "Pide la contraseña y manda un código de 6 cifras al "
            + "email nuevo (caduca en 15 minutos). El email no cambia hasta confirmarlo.")
    @ApiResponse(responseCode = "202", description = "Código enviado")
    @ApiResponse(responseCode = "400", description = "Contraseña incorrecta (errors.password) o email no válido o igual al actual (errors.email)", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @ApiResponse(responseCode = "409", description = "Ese email ya es de otra cuenta (field = email)", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "429", description = "Demasiados intentos o emails (cabecera Retry-After en segundos)", content = @Content(mediaType = "application/problem+json"))
    @PostMapping("/email")
    public ResponseEntity<Void> requestEmailChange(@Parameter(hidden = true) @AuthenticationPrincipal
    UUID userId,
            @Valid @RequestBody
            ChangeEmailRequest request) {
        emailChangeUseCase.request(userId, request.newEmail(), request.password());
        return ResponseEntity.accepted().build();
    }

    @Operation(summary = "Confirmar cambio de email", description = "Con el código recibido, cambia el email y avisa "
            + "a la dirección antigua. Tras 5 códigos incorrectos hay que pedir otro.")
    @ApiResponse(responseCode = "200", description = "Email cambiado")
    @ApiResponse(responseCode = "400", description = "Código incorrecto o caducado (errors.code)", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @ApiResponse(responseCode = "409", description = "Mientras tanto otra cuenta se ha registrado con ese email", content = @Content(mediaType = "application/problem+json"))
    @PostMapping("/email/confirm")
    public EmailResponse confirmEmailChange(@Parameter(hidden = true) @AuthenticationPrincipal
    UUID userId,
            @Valid @RequestBody
            ConfirmEmailChangeRequest request) {
        return new EmailResponse(emailChangeUseCase.confirm(userId, request.code()));
    }
}
