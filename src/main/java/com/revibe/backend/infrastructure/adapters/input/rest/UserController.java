package com.revibe.backend.infrastructure.adapters.input.rest;

import com.revibe.backend.application.ports.input.auth.ChangePasswordCommand;
import com.revibe.backend.application.ports.input.auth.ChangePasswordUseCase;
import com.revibe.backend.application.ports.input.user.AvatarUseCase;
import com.revibe.backend.application.ports.input.user.ChangeVisibilityCommand;
import com.revibe.backend.application.ports.input.user.ChangeVisibilityUseCase;
import com.revibe.backend.application.ports.input.user.GetCurrentUserUseCase;
import com.revibe.backend.application.ports.input.user.UpdateProfileCommand;
import com.revibe.backend.application.ports.input.user.UpdateProfileUseCase;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.ChangePasswordRequest;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.ChangeVisibilityRequest;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.MediaUploadRequest;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.MediaUploadResponse;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.SetAvatarRequest;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.UpdateProfileRequest;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.UserResponse;
import com.revibe.backend.infrastructure.adapters.input.rest.security.BearerToken;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoints del usuario de la sesión. El principal que deja OpaqueTokenAuthFilter es el UUID del usuario.
 */
@Tag(name = "Users", description = "Usuario de la sesión actual")
@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
public class UserController {

    private final GetCurrentUserUseCase getCurrentUserUseCase;
    private final ChangePasswordUseCase changePasswordUseCase;
    private final ChangeVisibilityUseCase changeVisibilityUseCase;
    private final UpdateProfileUseCase updateProfileUseCase;
    private final AvatarUseCase avatarUseCase;

    @Operation(summary = "Usuario actual", description = "Datos del usuario dueño del token, con su bio, avatar, si "
            + "la cuenta es privada y si es moderador. Sirve también para comprobar al abrir la app si el token "
            + "guardado sigue siendo válido.")
    @ApiResponse(responseCode = "200", description = "Usuario de la sesión")
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @GetMapping("/me")
    public UserResponse me(@Parameter(hidden = true) @AuthenticationPrincipal
    UUID userId) {
        return UserResponse.from(getCurrentUserUseCase.getCurrentUser(userId));
    }

    @Operation(summary = "Cambiar contraseña", description = "Pide la contraseña actual. Cierra las sesiones de los "
            + "demás dispositivos; esta sigue abierta.")
    @ApiResponse(responseCode = "204", description = "Contraseña cambiada")
    @ApiResponse(responseCode = "400", description = "Contraseña actual incorrecta o nueva no válida (campo errors)", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "429", description = "Demasiados intentos con la contraseña actual incorrecta", content = @Content(mediaType = "application/problem+json"))
    @PostMapping("/me/password")
    public ResponseEntity<Void> changePassword(@Parameter(hidden = true) @AuthenticationPrincipal
    UUID userId,
            @Parameter(hidden = true) @RequestHeader(HttpHeaders.AUTHORIZATION)
            String authorization,
            @Valid @RequestBody
            ChangePasswordRequest request) {
        // El filtro ya ha validado el token: aquí siempre está
        String token = BearerToken.from(authorization).orElseThrow();
        changePasswordUseCase.changePassword(
                new ChangePasswordCommand(userId, token, request.currentPassword(), request.newPassword()));
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Cambiar visibilidad del perfil", description = "Hace el perfil del usuario de la sesión "
            + "privado (isPrivate = true) o público (isPrivate = false). Repetir la misma petición no cambia nada.")
    @ApiResponse(responseCode = "204", description = "Visibilidad cambiada")
    @ApiResponse(responseCode = "400", description = "Falta isPrivate o el body no es válido (campo errors)", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @ApiResponse(responseCode = "404", description = "El usuario de la sesión ya no existe", content = @Content(mediaType = "application/problem+json"))
    @PostMapping("/me/visibility")
    public ResponseEntity<Void> changeVisibility(@Parameter(hidden = true) @AuthenticationPrincipal
    UUID userId,
            @Valid @RequestBody
            ChangeVisibilityRequest request) {
        // El usuario sale siempre del token, nunca del body: si no, cualquiera podría cambiar el perfil de otro
        changeVisibilityUseCase.changeVisibility(new ChangeVisibilityCommand(userId, request.isPrivate()));
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Editar perfil", description = "Cambia solo los campos que vienen: firstName, lastName, bio y "
            + "username. lastName y bio vacíos se quitan. El username se puede cambiar una vez cada 14 días "
            + "(nextUsernameChangeAt dice desde cuándo). Si algo no vale no se cambia nada.")
    @ApiResponse(responseCode = "200", description = "Perfil actualizado")
    @ApiResponse(responseCode = "400", description = "Algún campo no es válido (campo errors)", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @ApiResponse(responseCode = "409", description = "El username ya es de otro (field = username), o lo cambiaste hace menos de 14 días (nextChangeAt)", content = @Content(mediaType = "application/problem+json"))
    @PatchMapping("/me")
    public UserResponse updateProfile(@Parameter(hidden = true) @AuthenticationPrincipal
    UUID userId,
            @Valid @RequestBody
            UpdateProfileRequest request) {
        return UserResponse.from(updateProfileUseCase.update(new UpdateProfileCommand(userId, request.firstName(),
                request.lastName(), request.bio(), request.username())));
    }

    @Operation(summary = "Pedir subida del avatar", description = "Devuelve una URL firmada para subir la foto de "
            + "perfil directamente al almacén (PUT con las cabeceras que vienen) y la key con la que confirmarla en "
            + "PUT /users/me/avatar. JPEG, PNG o WebP de hasta 5 MB.")
    @ApiResponse(responseCode = "200", description = "URL para subir")
    @ApiResponse(responseCode = "400", description = "Tipo o tamaño no válidos (campo errors)", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @PostMapping("/me/avatar/upload")
    public MediaUploadResponse requestAvatarUpload(@Parameter(hidden = true) @AuthenticationPrincipal
    UUID userId,
            @Valid @RequestBody
            MediaUploadRequest request) {
        var ticket = avatarUseCase.requestUpload(userId, request.contentType(), request.sizeBytes());
        return MediaUploadResponse.of(ticket.key(), ticket.upload());
    }

    @Operation(summary = "Poner avatar", description = "Confirma la foto ya subida y la pone como avatar. La anterior "
            + "se borra. Repetir con la misma key no cambia nada.")
    @ApiResponse(responseCode = "200", description = "Avatar cambiado")
    @ApiResponse(responseCode = "400", description = "La key no es de un avatar tuyo (campo errors)", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @ApiResponse(responseCode = "409", description = "La foto aún no se ha subido: reintenta", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "422", description = "Lo subido no es una imagen válida o pasa de 5 MB; se ha borrado", content = @Content(mediaType = "application/problem+json"))
    @PutMapping("/me/avatar")
    public UserResponse setAvatar(@Parameter(hidden = true) @AuthenticationPrincipal
    UUID userId,
            @Valid @RequestBody
            SetAvatarRequest request) {
        return UserResponse.from(avatarUseCase.setAvatar(userId, request.key().strip()));
    }

    @Operation(summary = "Quitar avatar", description = "Vuelve a las iniciales. Sin avatar no hace nada.")
    @ApiResponse(responseCode = "200", description = "Avatar quitado")
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @DeleteMapping("/me/avatar")
    public UserResponse removeAvatar(@Parameter(hidden = true) @AuthenticationPrincipal
    UUID userId) {
        return UserResponse.from(avatarUseCase.removeAvatar(userId));
    }
}
