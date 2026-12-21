package com.revibe.backend.infrastructure.adapters.input.rest;

import com.revibe.backend.application.ports.input.auth.TwoFactorUseCase;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.BackupCodesResponse;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.DisableTwoFactorRequest;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.TwoFactorCodeRequest;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.TwoFactorSetupResponse;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.TwoFactorStatusResponse;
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
import org.springframework.web.bind.annotation.GetMapping;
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
            + "del setup y activa la 2FA. Desde entonces el login pide el código. Devuelve 10 códigos de respaldo "
            + "para entrar si se pierde el móvil: la app los enseña una vez y no se pueden volver a ver.")
    @ApiResponse(responseCode = "200", description = "2FA activada. backupCodes: 10 códigos de respaldo que hay que enseñar una sola vez")
    @ApiResponse(responseCode = "400", description = "Código incorrecto o con formato no válido (campo errors)", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @ApiResponse(responseCode = "409", description = "La 2FA ya está activada, o no se ha hecho el setup", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "429", description = "Demasiados códigos incorrectos (cabecera Retry-After en segundos)", content = @Content(mediaType = "application/problem+json"))
    @PostMapping("/enable")
    public BackupCodesResponse enable(@Parameter(hidden = true) @AuthenticationPrincipal
    UUID userId,
            @Valid @RequestBody
            TwoFactorCodeRequest request) {
        return new BackupCodesResponse(twoFactorUseCase.enable(userId, request.code()));
    }

    @Operation(summary = "Estado de la 2FA", description = "Si está activada y cuántos códigos de respaldo quedan sin "
            + "usar.")
    @ApiResponse(responseCode = "200", description = "Estado")
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @GetMapping
    public TwoFactorStatusResponse status(@Parameter(hidden = true) @AuthenticationPrincipal
    UUID userId) {
        var status = twoFactorUseCase.status(userId);
        return new TwoFactorStatusResponse(status.enabled(), status.backupCodesRemaining());
    }

    @Operation(summary = "Desactivar la 2FA", description = "Pide la contraseña y un código: el de la app o uno de "
            + "respaldo (por si se ha perdido el móvil). Borra también los códigos de respaldo.")
    @ApiResponse(responseCode = "204", description = "2FA desactivada")
    @ApiResponse(responseCode = "400", description = "Contraseña (errors.password) o código (errors.code) incorrectos", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @ApiResponse(responseCode = "409", description = "La 2FA no está activada", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "429", description = "Demasiados fallos (cabecera Retry-After en segundos)", content = @Content(mediaType = "application/problem+json"))
    @PostMapping("/disable")
    public ResponseEntity<Void> disable(@Parameter(hidden = true) @AuthenticationPrincipal
    UUID userId,
            @Valid @RequestBody
            DisableTwoFactorRequest request) {
        twoFactorUseCase.disable(userId, request.password(), request.code());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Nuevos códigos de respaldo", description = "Genera 10 códigos nuevos con un código de la "
            + "app; los anteriores dejan de valer.")
    @ApiResponse(responseCode = "200", description = "Los códigos nuevos")
    @ApiResponse(responseCode = "400", description = "Código incorrecto (campo errors)", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @ApiResponse(responseCode = "409", description = "La 2FA no está activada", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "429", description = "Demasiados códigos incorrectos (cabecera Retry-After en segundos)", content = @Content(mediaType = "application/problem+json"))
    @PostMapping("/backup-codes")
    public BackupCodesResponse regenerateBackupCodes(@Parameter(hidden = true) @AuthenticationPrincipal
    UUID userId,
            @Valid @RequestBody
            TwoFactorCodeRequest request) {
        return new BackupCodesResponse(twoFactorUseCase.regenerateBackupCodes(userId, request.code()));
    }
}
