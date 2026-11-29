package com.revibe.backend.infrastructure.adapters.input.rest;

import com.revibe.backend.application.ports.input.auth.TwoFactorUseCase;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.TwoFactorCodeRequest;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.TwoFactorSetupResponse;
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

@Tag(name = "2FA", description = "Verificación en dos pasos con app de autenticación (TOTP)")
@RestController
@RequestMapping("/api/v1/users/me/2fa")
@RequiredArgsConstructor
public class TwoFactorController {

    private final TwoFactorUseCase twoFactorUseCase;

    @Operation(summary = "Empezar a activar la 2FA", description = "Genera un secreto nuevo y lo devuelve como URI "
            + "otpauth:// (para pintar un QR) y en texto. La 2FA aún NO queda activada: hay que confirmar con "
            + "POST /users/me/2fa/enable. Llamarlo otra vez sustituye el secreto anterior sin confirmar.")
    @ApiResponse(responseCode = "200", description = "Secreto generado")
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @ApiResponse(responseCode = "409", description = "La 2FA ya está activada", content = @Content(mediaType = "application/problem+json"))
    @PostMapping("/setup")
    public TwoFactorSetupResponse setup(@Parameter(hidden = true) @AuthenticationPrincipal
    UUID userId) {
        return TwoFactorSetupResponse.from(twoFactorUseCase.startSetup(userId));
    }

    @Operation(summary = "Confirmar y activar la 2FA", description = "Comprueba un código de la app con el secreto "
            + "del setup y activa la 2FA. Desde entonces el login pide el código.")
    @ApiResponse(responseCode = "204", description = "2FA activada")
    @ApiResponse(responseCode = "400", description = "Código incorrecto o con formato no válido (campo errors)", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @ApiResponse(responseCode = "409", description = "La 2FA ya está activada, o no se ha hecho el setup", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "429", description = "Demasiados códigos incorrectos (cabecera Retry-After en segundos)", content = @Content(mediaType = "application/problem+json"))
    @PostMapping("/enable")
    public ResponseEntity<Void> enable(@Parameter(hidden = true) @AuthenticationPrincipal
    UUID userId,
            @Valid @RequestBody
            TwoFactorCodeRequest request) {
        twoFactorUseCase.enable(userId, request.code());
        return ResponseEntity.noContent().build();
    }
}
