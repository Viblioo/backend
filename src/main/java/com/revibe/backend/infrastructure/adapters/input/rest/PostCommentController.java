package com.revibe.backend.infrastructure.adapters.input.rest;

import com.revibe.backend.application.ports.input.post.PostCommentUseCase;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.CommentPageResponse;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.CommentResponse;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.CreateCommentRequest;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.PostLikeResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Comentarios de una publicación: los ve y escribe quien puede ver la publicación. */
@Tag(name = "Publicaciones", description = "Publicar fotos del álbum de un plan")
@RestController
@RequestMapping("/api/v1/posts/{postId}/comments")
@RequiredArgsConstructor
public class PostCommentController {

    private final PostCommentUseCase commentUseCase;

    @Operation(summary = "Ver comentarios", description = "Del más antiguo al más reciente, sin las respuestas: cada uno trae cuántas tiene en replyCount. No salen los de usuarios con los que hay un bloqueo.")
    @ApiResponse(responseCode = "200", description = "Una página de comentarios")
    @ApiResponse(responseCode = "400", description = "Cursor no válido", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @ApiResponse(responseCode = "404", description = "La publicación no existe o no puedes verla", content = @Content(mediaType = "application/problem+json"))
    @GetMapping
    public ResponseEntity<CommentPageResponse> list(@PathVariable
    UUID postId,
            @Parameter(description = "nextCursor de la página anterior") @RequestParam(required = false)
            String cursor,
            @Parameter(description = "Comentarios por página (20 por defecto, 50 como mucho)") @RequestParam(required = false)
            Integer limit,
            @Parameter(hidden = true) @AuthenticationPrincipal
            UUID userId) {
        var page = commentUseCase.list(postId, userId, PostCursorCodec.decode(cursor), limit);
        return ResponseEntity.ok(CommentPageResponse.from(page));
    }

    @Operation(summary = "Ver respuestas de un comentario", description = "Del más antiguo al más reciente. No salen las de usuarios con los que hay un bloqueo.")
    @ApiResponse(responseCode = "200", description = "Una página de respuestas")
    @ApiResponse(responseCode = "400", description = "Cursor no válido", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @ApiResponse(responseCode = "404", description = "La publicación o el comentario no existen o no puedes verlos", content = @Content(mediaType = "application/problem+json"))
    @GetMapping("/{commentId}/replies")
    public ResponseEntity<CommentPageResponse> listReplies(@PathVariable
    UUID postId, @PathVariable
    UUID commentId,
            @Parameter(description = "nextCursor de la página anterior") @RequestParam(required = false)
            String cursor,
            @Parameter(description = "Respuestas por página (20 por defecto, 50 como mucho)") @RequestParam(required = false)
            Integer limit,
            @Parameter(hidden = true) @AuthenticationPrincipal
            UUID userId) {
        var page = commentUseCase.listReplies(postId, commentId, userId, PostCursorCodec.decode(cursor), limit);
        return ResponseEntity.ok(CommentPageResponse.from(page));
    }

    @Operation(summary = "Comentar o responder", description = "Entre 1 y 1000 caracteres. Con replyToId responde a ese comentario.")
    @ApiResponse(responseCode = "201", description = "Comentario creado")
    @ApiResponse(responseCode = "400", description = "Comentario vacío o demasiado largo", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @ApiResponse(responseCode = "404", description = "La publicación o el comentario al que respondes no existen o no puedes verlos", content = @Content(mediaType = "application/problem+json"))
    @PostMapping
    public ResponseEntity<CommentResponse> add(@PathVariable
    UUID postId, @Valid @RequestBody
    CreateCommentRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal
            UUID userId) {
        var comment = commentUseCase.add(postId, userId, request.body(), request.replyToId());
        return ResponseEntity.status(HttpStatus.CREATED).body(CommentResponse.from(comment));
    }

    @Operation(summary = "Dar like a un comentario", description = "También a una respuesta. Repetirlo no cuenta dos veces. Devuelve cómo queda.")
    @ApiResponse(responseCode = "200", description = "Likes del comentario")
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @ApiResponse(responseCode = "404", description = "La publicación o el comentario no existen o no puedes verlos", content = @Content(mediaType = "application/problem+json"))
    @PutMapping("/{commentId}/like")
    public ResponseEntity<PostLikeResponse> like(@PathVariable
    UUID postId, @PathVariable
    UUID commentId,
            @Parameter(hidden = true) @AuthenticationPrincipal
            UUID userId) {
        return ResponseEntity.ok(PostLikeResponse.from(commentUseCase.like(postId, commentId, userId)));
    }

    @Operation(summary = "Quitar like a un comentario", description = "Sin like no hace nada. Devuelve cómo queda.")
    @ApiResponse(responseCode = "200", description = "Likes del comentario")
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @ApiResponse(responseCode = "404", description = "La publicación o el comentario no existen o no puedes verlos", content = @Content(mediaType = "application/problem+json"))
    @DeleteMapping("/{commentId}/like")
    public ResponseEntity<PostLikeResponse> unlike(@PathVariable
    UUID postId, @PathVariable
    UUID commentId,
            @Parameter(hidden = true) @AuthenticationPrincipal
            UUID userId) {
        return ResponseEntity.ok(PostLikeResponse.from(commentUseCase.unlike(postId, commentId, userId)));
    }

    @Operation(summary = "Borrar comentario", description = "Quien lo escribió o el autor de la publicación. Con él se borran sus respuestas.")
    @ApiResponse(responseCode = "204", description = "Comentario borrado")
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @ApiResponse(responseCode = "403", description = "No puedes borrar este comentario", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "404", description = "El comentario no existe o no es de esa publicación", content = @Content(mediaType = "application/problem+json"))
    @DeleteMapping("/{commentId}")
    public ResponseEntity<Void> delete(@PathVariable
    UUID postId, @PathVariable
    UUID commentId,
            @Parameter(hidden = true) @AuthenticationPrincipal
            UUID userId) {
        commentUseCase.delete(postId, commentId, userId);
        return ResponseEntity.noContent().build();
    }
}
