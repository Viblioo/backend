package com.revibe.backend.infrastructure.adapters.input.rest;

import com.revibe.backend.application.ports.input.user.FollowListQuery;
import com.revibe.backend.application.ports.input.user.FollowListUseCase;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.FollowListResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Listas de seguidores y seguidos. /me/... son literales y Spring los prefiere a /{userId}/... */
@Tag(name = "Social", description = "Seguir, solicitudes, amigos y bloqueos")
@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
public class FollowListController {

    private final FollowListUseCase followListUseCase;

    @Operation(summary = "Seguidores", description = "Quién sigue a este usuario, del más reciente al más antiguo. "
            + "followedByMe dice si tú ya sigues a cada uno. No sale nadie con un bloqueo contigo. En una cuenta "
            + "privada solo si la sigues.")
    @ApiResponse(responseCode = "200", description = "Una página")
    @ApiResponse(responseCode = "400", description = "Cursor no válido", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @ApiResponse(responseCode = "403", description = "Cuenta privada que no sigues", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "404", description = "No existe, no está activo o te ha bloqueado", content = @Content(mediaType = "application/problem+json"))
    @GetMapping("/{userId}/followers")
    public FollowListResponse followers(@PathVariable
    UUID userId,
            @Parameter(description = "nextCursor de la página anterior") @RequestParam(required = false)
            String cursor,
            @Parameter(description = "De 1 a 100 (30 por defecto)") @RequestParam(required = false)
            Integer limit,
            @Parameter(hidden = true) @AuthenticationPrincipal
            UUID me) {
        var page = followListUseCase
                .followers(new FollowListQuery(me, userId, FollowCursorCodec.decode(cursor), limit));
        return FollowListResponse.from(page, FollowCursorCodec.encode(page.next()));
    }

    @Operation(summary = "Seguidos", description = "A quién sigue este usuario. Mismas reglas que seguidores.")
    @ApiResponse(responseCode = "200", description = "Una página")
    @ApiResponse(responseCode = "400", description = "Cursor no válido", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @ApiResponse(responseCode = "403", description = "Cuenta privada que no sigues", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "404", description = "No existe, no está activo o te ha bloqueado", content = @Content(mediaType = "application/problem+json"))
    @GetMapping("/{userId}/following")
    public FollowListResponse following(@PathVariable
    UUID userId,
            @Parameter(description = "nextCursor de la página anterior") @RequestParam(required = false)
            String cursor,
            @Parameter(description = "De 1 a 100 (30 por defecto)") @RequestParam(required = false)
            Integer limit,
            @Parameter(hidden = true) @AuthenticationPrincipal
            UUID me) {
        var page = followListUseCase
                .following(new FollowListQuery(me, userId, FollowCursorCodec.decode(cursor), limit));
        return FollowListResponse.from(page, FollowCursorCodec.encode(page.next()));
    }

    @Operation(summary = "Mis seguidores", description = "Igual que /users/{tuId}/followers.")
    @ApiResponse(responseCode = "200", description = "Una página")
    @GetMapping("/me/followers")
    public FollowListResponse myFollowers(@RequestParam(required = false)
    String cursor, @RequestParam(required = false)
    Integer limit,
            @Parameter(hidden = true) @AuthenticationPrincipal
            UUID me) {
        return followers(me, cursor, limit, me);
    }

    @Operation(summary = "Mis seguidos", description = "Igual que /users/{tuId}/following.")
    @ApiResponse(responseCode = "200", description = "Una página")
    @GetMapping("/me/following")
    public FollowListResponse myFollowing(@RequestParam(required = false)
    String cursor, @RequestParam(required = false)
    Integer limit,
            @Parameter(hidden = true) @AuthenticationPrincipal
            UUID me) {
        return following(me, cursor, limit, me);
    }
}
