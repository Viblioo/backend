package com.revibe.backend.infrastructure.adapters.input.rest;

import com.revibe.backend.application.ports.input.post.GetUserPostsQuery;
import com.revibe.backend.application.ports.input.post.GetUserPostsUseCase;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.FeedResponse;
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

/** Las publicaciones de un usuario, para su perfil. */
@Tag(name = "Publicaciones", description = "Publicar fotos del álbum de un plan")
@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
public class UserPostsController {

    private final GetUserPostsUseCase getUserPostsUseCase;

    @Operation(summary = "Publicaciones de un usuario", description = "De la más reciente a la más antigua, también las "
            + "tuyas con tu propio id. En una cuenta privada solo si la sigues. No salen las que se han quedado sin fotos.")
    @ApiResponse(responseCode = "200", description = "Una página (puede venir vacía)")
    @ApiResponse(responseCode = "400", description = "Cursor no válido", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @ApiResponse(responseCode = "403", description = "Cuenta privada que no sigues", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "404", description = "No existe, no está activo o hay un bloqueo entre los dos", content = @Content(mediaType = "application/problem+json"))
    @GetMapping("/{userId}/posts")
    public FeedResponse posts(@PathVariable
    UUID userId,
            @Parameter(description = "nextCursor de la página anterior") @RequestParam(required = false)
            String cursor,
            @Parameter(description = "Publicaciones por página (20 por defecto, 50 como mucho)") @RequestParam(required = false)
            Integer limit,
            @Parameter(hidden = true) @AuthenticationPrincipal
            UUID me) {
        var page = getUserPostsUseCase
                .get(new GetUserPostsQuery(me, userId, PostCursorCodec.decode(cursor), limit));
        return FeedResponse.from(page);
    }
}
