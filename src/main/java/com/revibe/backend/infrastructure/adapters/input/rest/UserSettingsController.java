package com.revibe.backend.infrastructure.adapters.input.rest;

import com.revibe.backend.application.ports.input.user.UpdateSettingsCommand;
import com.revibe.backend.application.ports.input.user.UserSettingsUseCase;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.SettingsResponse;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.UpdateSettingsRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Ajustes del usuario de la sesión. Como en UserController, el usuario sale siempre del token. */
@Tag(name = "Settings", description = "Ajustes del usuario de la sesión: idioma y notificaciones")
@RestController
@RequestMapping("/api/v1/users/me/settings")
@RequiredArgsConstructor
public class UserSettingsController {

    private final UserSettingsUseCase settingsUseCase;

    @Operation(summary = "Ver ajustes", description = "Si el usuario nunca los ha cambiado, devuelve los valores por defecto.")
    @ApiResponse(responseCode = "200", description = "Ajustes del usuario")
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @GetMapping
    public SettingsResponse get(@Parameter(hidden = true) @AuthenticationPrincipal
    UUID userId) {
        return SettingsResponse.from(settingsUseCase.get(userId));
    }

    @Operation(summary = "Cambiar ajustes", description = "Solo cambia los campos que vengan en el body. En "
            + "notificationPrefs solo cambian los tipos que vengan; el resto se quedan como estaban. Devuelve los "
            + "ajustes como quedan.")
    @ApiResponse(responseCode = "200", description = "Ajustes cambiados")
    @ApiResponse(responseCode = "400", description = "Idioma no válido o demasiadas preferencias (campo errors)", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @PatchMapping
    public SettingsResponse update(@Parameter(hidden = true) @AuthenticationPrincipal
    UUID userId,
            @Valid @RequestBody
            UpdateSettingsRequest request) {
        return SettingsResponse.from(settingsUseCase
                .update(new UpdateSettingsCommand(userId, request.language(), request.notificationPrefs())));
    }
}
