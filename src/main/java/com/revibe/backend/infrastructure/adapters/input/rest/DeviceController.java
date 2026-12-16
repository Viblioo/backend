package com.revibe.backend.infrastructure.adapters.input.rest;

import com.revibe.backend.application.ports.input.notification.DevicesUseCase;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.RegisterDeviceRequest;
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
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Notifications", description = "Pantalla de actividad y móviles que reciben push")
@RestController
@RequestMapping("/api/v1/users/me/devices")
@RequiredArgsConstructor
public class DeviceController {

    private final DevicesUseCase devicesUseCase;

    @Operation(summary = "Registrar el móvil", description = "Al iniciar sesión, al abrir la app y cuando Firebase "
            + "cambie el token. Si el token era de otra cuenta, pasa a la tuya.")
    @ApiResponse(responseCode = "204", description = "Registrado o actualizado")
    @ApiResponse(responseCode = "400", description = "Datos no válidos (campo errors)", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @PutMapping
    public ResponseEntity<Void> register(@Parameter(hidden = true) @AuthenticationPrincipal
    UUID me,
            @Valid @RequestBody
            RegisterDeviceRequest request) {
        devicesUseCase.register(request.toCommand(me));
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Quitar el móvil", description = "Llámalo antes de cerrar sesión: ese móvil deja de recibir "
            + "push. Si el token no es tuyo no hace nada.")
    @ApiResponse(responseCode = "204", description = "Ya no recibe push")
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @DeleteMapping("/{pushToken}")
    public ResponseEntity<Void> unregister(@PathVariable
    String pushToken,
            @Parameter(hidden = true) @AuthenticationPrincipal
            UUID me) {
        devicesUseCase.unregister(me, pushToken);
        return ResponseEntity.noContent().build();
    }
}
