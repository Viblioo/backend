package com.revibe.backend.infrastructure.adapters.input.rest;

import com.revibe.backend.application.ports.input.post.CreatePostCommand;
import com.revibe.backend.application.ports.input.post.CreatePostUseCase;
import com.revibe.backend.application.ports.input.post.DeletePostCommand;
import com.revibe.backend.application.ports.input.post.DeletePostUseCase;
import com.revibe.backend.application.ports.input.post.GetPostUseCase;
import com.revibe.backend.application.ports.input.post.LikePostUseCase;
import com.revibe.backend.application.ports.input.post.UpdatePostCommand;
import com.revibe.backend.application.ports.input.post.UpdatePostUseCase;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.CreatePostRequest;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.PostLikeResponse;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.PostResponse;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.UpdatePostRequest;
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
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Publicaciones: fotos elegidas del álbum de un plan ya terminado, con portada, título y lugar. */
@Tag(name = "Publicaciones", description = "Publicar fotos del álbum de un plan")
@RestController
@RequestMapping("/api/v1/posts")
@RequiredArgsConstructor
public class PostController {

    private final CreatePostUseCase createPostUseCase;
    private final UpdatePostUseCase updatePostUseCase;
    private final DeletePostUseCase deletePostUseCase;
    private final GetPostUseCase getPostUseCase;
    private final LikePostUseCase likePostUseCase;

    @Operation(summary = "Crear publicación", description = "Fotos y vídeos del álbum de un plan en el que participas (photoIds vale para los dos), uno de ellos de portada, con título y lugar. Solo cuando el plan ha terminado y el álbum está revelado. Todos tienen que ser del mismo plan. Cada elemento de la respuesta dice su mediaType; los vídeos traen durationMs y posterUrl.")
    @ApiResponse(responseCode = "201", description = "Publicación creada")
    @ApiResponse(responseCode = "400", description = "Datos no válidos, fotos de otro plan o borradas, o portada que no está entre las fotos", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @ApiResponse(responseCode = "403", description = "No participas en el plan", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "404", description = "El plan no existe", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "409", description = "El plan no ha terminado: el álbum aún no está revelado", content = @Content(mediaType = "application/problem+json"))
    @PostMapping
    public ResponseEntity<PostResponse> create(@Valid @RequestBody
    CreatePostRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal
            UUID userId) {
        var post = createPostUseCase
                .create(new CreatePostCommand(userId, request.eventId(), request.title(), request.description(),
                        request.placeName(), request.lat(), request.lon(), request.photoIds(), request.coverPhotoId()));
        return ResponseEntity.status(HttpStatus.CREATED).body(PostResponse.from(post));
    }

    @Operation(summary = "Editar publicación", description = "Cambia solo los campos que vienen; una descripción vacía la quita. photoIds sustituye todas las fotos y su orden. Solo el autor.")
    @ApiResponse(responseCode = "200", description = "Publicación actualizada")
    @ApiResponse(responseCode = "400", description = "Datos no válidos, fotos de otro plan o borradas, o portada que no está entre las fotos", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @ApiResponse(responseCode = "403", description = "No eres el autor, o cambias las fotos sin participar ya en el plan", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "404", description = "La publicación no existe", content = @Content(mediaType = "application/problem+json"))
    @PatchMapping("/{postId}")
    public ResponseEntity<PostResponse> update(@PathVariable
    UUID postId, @Valid @RequestBody
    UpdatePostRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal
            UUID userId) {
        var post = updatePostUseCase
                .update(new UpdatePostCommand(postId, userId, request.title(), request.description(),
                        request.placeName(), request.lat(), request.lon(), request.photoIds(), request.coverPhotoId()));
        return ResponseEntity.ok(PostResponse.from(post));
    }

    @Operation(summary = "Ver publicación", description = "La ve su autor y, si no hay un bloqueo entre los dos, cualquiera si la cuenta es pública o solo quien la sigue si es privada.")
    @ApiResponse(responseCode = "200", description = "La publicación")
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @ApiResponse(responseCode = "404", description = "La publicación no existe o no puedes verla", content = @Content(mediaType = "application/problem+json"))
    @GetMapping("/{postId}")
    public ResponseEntity<PostResponse> get(@PathVariable
    UUID postId,
            @Parameter(hidden = true) @AuthenticationPrincipal
            UUID userId) {
        return ResponseEntity.ok(PostResponse.from(getPostUseCase.get(postId, userId)));
    }

    @Operation(summary = "Dar like", description = "Repetirlo no cuenta dos veces. Devuelve cómo queda.")
    @ApiResponse(responseCode = "200", description = "Like dado")
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @ApiResponse(responseCode = "404", description = "La publicación no existe o no puedes verla", content = @Content(mediaType = "application/problem+json"))
    @PutMapping("/{postId}/like")
    public ResponseEntity<PostLikeResponse> like(@PathVariable
    UUID postId,
            @Parameter(hidden = true) @AuthenticationPrincipal
            UUID userId) {
        return ResponseEntity.ok(PostLikeResponse.from(likePostUseCase.like(postId, userId)));
    }

    @Operation(summary = "Quitar like", description = "Sin like no hace nada. Devuelve cómo queda.")
    @ApiResponse(responseCode = "200", description = "Like quitado")
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @ApiResponse(responseCode = "404", description = "La publicación no existe o no puedes verla", content = @Content(mediaType = "application/problem+json"))
    @DeleteMapping("/{postId}/like")
    public ResponseEntity<PostLikeResponse> unlike(@PathVariable
    UUID postId,
            @Parameter(hidden = true) @AuthenticationPrincipal
            UUID userId) {
        return ResponseEntity.ok(PostLikeResponse.from(likePostUseCase.unlike(postId, userId)));
    }

    @Operation(summary = "Borrar publicación", description = "Solo el autor. Las fotos siguen en el álbum del plan.")
    @ApiResponse(responseCode = "204", description = "Publicación borrada")
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @ApiResponse(responseCode = "403", description = "No eres el autor", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "404", description = "La publicación no existe", content = @Content(mediaType = "application/problem+json"))
    @DeleteMapping("/{postId}")
    public ResponseEntity<Void> delete(@PathVariable
    UUID postId,
            @Parameter(hidden = true) @AuthenticationPrincipal
            UUID userId) {
        deletePostUseCase.delete(new DeletePostCommand(postId, userId));
        return ResponseEntity.noContent().build();
    }
}
