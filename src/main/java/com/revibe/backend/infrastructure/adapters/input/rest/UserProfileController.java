package com.revibe.backend.infrastructure.adapters.input.rest;

import com.revibe.backend.application.ports.input.user.UserProfileUseCase;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.UserCardResponse;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.UserProfileResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Ver a otros usuarios: perfil y búsqueda. /me y /search son literales y Spring los prefiere a /{userId}. */
@Tag(name = "Users", description = "Usuario de la sesión actual")
@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
public class UserProfileController {

    private final UserProfileUseCase userProfileUseCase;

    @Operation(summary = "Buscar usuarios", description = "Por username o nombre, sin distinguir mayúsculas. Primero el "
            + "username exacto, luego los que empiezan por el texto. No salen tú, ni usuarios no activos, ni nadie con "
            + "un bloqueo contigo en ningún sentido.")
    @ApiResponse(responseCode = "200", description = "Usuarios encontrados (puede ser una lista vacía)")
    @ApiResponse(responseCode = "400", description = "q tiene menos de 2 caracteres", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @GetMapping("/search")
    public List<UserCardResponse> search(
            @Parameter(description = "Texto a buscar, mínimo 2 caracteres") @RequestParam(name = "q", required = false)
            String query,
            @Parameter(description = "Máximo de resultados, de 1 a 50 (20 por defecto)") @RequestParam(required = false)
            Integer limit,
            @Parameter(hidden = true) @AuthenticationPrincipal
            UUID me) {
        return userProfileUseCase.search(me, query, limit).stream().map(UserCardResponse::from).toList();
    }

    @Operation(summary = "Perfil de un usuario", description = "Nombre, avatar, bio, contadores y tu relación con él "
            + "(le sigues, te sigue, solicitudes pendientes, bloqueo). Con tu propio id, relationship es null.")
    @ApiResponse(responseCode = "200", description = "Perfil")
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @ApiResponse(responseCode = "404", description = "No existe, no está activo o te ha bloqueado", content = @Content(mediaType = "application/problem+json"))
    @GetMapping("/{userId}")
    public UserProfileResponse profile(@PathVariable
    UUID userId,
            @Parameter(hidden = true) @AuthenticationPrincipal
            UUID me) {
        return UserProfileResponse.from(userProfileUseCase.getProfile(me, userId));
    }
}
