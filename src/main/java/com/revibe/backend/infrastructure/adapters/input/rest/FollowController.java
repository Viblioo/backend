package com.revibe.backend.infrastructure.adapters.input.rest;

import com.revibe.backend.application.ports.input.social.FollowUseCase;
import com.revibe.backend.application.ports.input.social.FriendshipUseCase;
import com.revibe.backend.application.ports.input.social.SocialTargetCommand;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.FollowResponse;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.FollowStatsResponse;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.UserIdsResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Seguir, dejar de seguir y amigos. Dos usuarios que se siguen mutuamente son amigos. */
@Tag(name = "Social", description = "Seguimientos, solicitudes de seguimiento, amigos y bloqueos")
@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
public class FollowController {

    private final FollowUseCase followUseCase;
    private final FriendshipUseCase friendshipUseCase;

    @Operation(summary = "Seguir a un usuario", description = "Cuenta pública: le sigues ya (status following) y, si "
            + "él ya te seguía, pasáis a ser amigos. Cuenta privada: se le envía una solicitud (status requested).")
    @ApiResponse(responseCode = "200", description = "Siguiendo o solicitud enviada")
    @ApiResponse(responseCode = "400", description = "Intentas seguirte a ti mismo", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @ApiResponse(responseCode = "404", description = "El usuario no existe, no está activo o hay un bloqueo", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "409", description = "Ya le sigues o ya le has enviado una solicitud", content = @Content(mediaType = "application/problem+json"))
    @PostMapping("/{userId}/follow")
    public FollowResponse follow(@PathVariable
    UUID userId,
            @Parameter(hidden = true) @AuthenticationPrincipal
            UUID me) {
        return FollowResponse.from(followUseCase.follow(new SocialTargetCommand(me, userId)));
    }

    @Operation(summary = "Dejar de seguir", description = "Si erais amigos, dejáis de serlo.")
    @ApiResponse(responseCode = "204", description = "Ya no le sigues")
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @ApiResponse(responseCode = "404", description = "No le seguías", content = @Content(mediaType = "application/problem+json"))
    @DeleteMapping("/{userId}/follow")
    public ResponseEntity<Void> unfollow(@PathVariable
    UUID userId,
            @Parameter(hidden = true) @AuthenticationPrincipal
            UUID me) {
        followUseCase.unfollow(new SocialTargetCommand(me, userId));
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Quitar un seguidor", description = "Ese usuario deja de seguirte. Si erais amigos, dejáis de "
            + "serlo. Tú le sigues siguiendo si le seguías.")
    @ApiResponse(responseCode = "204", description = "Ya no te sigue")
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @ApiResponse(responseCode = "404", description = "No te seguía", content = @Content(mediaType = "application/problem+json"))
    @DeleteMapping("/me/followers/{userId}")
    public ResponseEntity<Void> removeFollower(@PathVariable
    UUID userId,
            @Parameter(hidden = true) @AuthenticationPrincipal
            UUID me) {
        followUseCase.removeFollower(new SocialTargetCommand(me, userId));
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Seguidores y seguidos", description = "Cuántos siguen al usuario y a cuántos sigue.")
    @ApiResponse(responseCode = "200", description = "Contadores")
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @ApiResponse(responseCode = "404", description = "El usuario no existe, no está activo o hay un bloqueo", content = @Content(mediaType = "application/problem+json"))
    @GetMapping("/{userId}/follow-stats")
    public FollowStatsResponse stats(@PathVariable
    UUID userId,
            @Parameter(hidden = true) @AuthenticationPrincipal
            UUID me) {
        return FollowStatsResponse.from(followUseCase.stats(new SocialTargetCommand(me, userId)));
    }

    @Operation(summary = "Mis amigos", description = "Usuarios a los que sigues y que te siguen.")
    @ApiResponse(responseCode = "200", description = "Ids de tus amigos")
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @GetMapping("/me/friends")
    public UserIdsResponse friends(@Parameter(hidden = true) @AuthenticationPrincipal
    UUID me) {
        return new UserIdsResponse(friendshipUseCase.findFriends(me));
    }
}
