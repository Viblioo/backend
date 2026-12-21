package com.revibe.backend.infrastructure.adapters.input.rest;

import com.revibe.backend.application.ports.input.post.GetFeedQuery;
import com.revibe.backend.application.ports.input.post.GetFeedUseCase;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.FeedResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** La feed: publicaciones propias y de la gente a la que sigues. */
@Tag(name = "Feed", description = "Publicaciones de la gente a la que sigues")
@RestController
@RequestMapping("/api/v1/feed")
@RequiredArgsConstructor
public class FeedController {

    private final GetFeedUseCase getFeedUseCase;

    @Operation(summary = "Ver la feed", description = "Tus publicaciones y las de quien sigues, de la más reciente a la más antigua. No salen las de usuarios con los que hay un bloqueo ni las que se han quedado sin fotos.")
    @ApiResponse(responseCode = "200", description = "Una página de la feed")
    @ApiResponse(responseCode = "400", description = "Cursor no válido", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @GetMapping
    public ResponseEntity<FeedResponse> get(
            @Parameter(description = "nextCursor de la página anterior") @RequestParam(required = false)
            String cursor,
            @Parameter(description = "Publicaciones por página (20 por defecto, 50 como mucho)") @RequestParam(required = false)
            Integer limit,
            @Parameter(hidden = true) @AuthenticationPrincipal
            UUID userId) {
        var page = getFeedUseCase.get(new GetFeedQuery(userId, PostCursorCodec.decode(cursor), limit));
        return ResponseEntity.ok(FeedResponse.from(page));
    }
}
