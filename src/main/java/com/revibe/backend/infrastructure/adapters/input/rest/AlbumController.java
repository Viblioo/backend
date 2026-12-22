package com.revibe.backend.infrastructure.adapters.input.rest;

import com.revibe.backend.application.ports.input.album.ConfirmPhotoUploadCommand;
import com.revibe.backend.application.ports.input.album.ConfirmPhotoUploadUseCase;
import com.revibe.backend.application.ports.input.album.DeletePhotoCommand;
import com.revibe.backend.application.ports.input.album.DeletePhotoUseCase;
import com.revibe.backend.application.ports.input.album.GetAlbumQuery;
import com.revibe.backend.application.ports.input.album.GetAlbumUseCase;
import com.revibe.backend.application.ports.input.album.RequestPhotoUploadCommand;
import com.revibe.backend.application.ports.input.album.RequestPhotoUploadUseCase;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.AlbumResponse;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.ConfirmPhotoUploadRequest;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.ConfirmedPhotoResponse;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.PhotoUploadResponse;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.RequestPhotoUploadRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * El álbum secreto, con fotos y vídeos cortos. Subir son tres pasos: pedir la URL (aquí), hacer el PUT directamente al
 * almacén (en un vídeo, también el de su portada) y confirmar (aquí). Hasta que acaba el plan nadie recibe la URL de
 * ninguna foto ni vídeo, solo su blurHash.
 */
@Tag(name = "Álbum", description = "Álbum secreto del plan: fotos y vídeos borrosos hasta que acaba")
@RestController
@RequestMapping("/api/v1/events/{eventId}/album")
@RequiredArgsConstructor
public class AlbumController {

    private final RequestPhotoUploadUseCase requestPhotoUploadUseCase;
    private final ConfirmPhotoUploadUseCase confirmPhotoUploadUseCase;
    private final GetAlbumUseCase getAlbumUseCase;
    private final DeletePhotoUseCase deletePhotoUseCase;

    @Operation(summary = "Ver el álbum", description = "Fase del álbum y una página de fotos y vídeos, del más reciente al más antiguo. Mientras dura el plan todos vienen sin url ni posterUrl, solo con blurHash.")
    @ApiResponse(responseCode = "200", description = "El álbum")
    @ApiResponse(responseCode = "400", description = "Cursor no válido", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @ApiResponse(responseCode = "403", description = "No participas en el evento", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "404", description = "El evento no existe", content = @Content(mediaType = "application/problem+json"))
    @GetMapping
    public ResponseEntity<AlbumResponse> get(@PathVariable
    UUID eventId,
            @Parameter(description = "nextCursor de la página anterior") @RequestParam(required = false)
            String cursor,
            @Parameter(description = "Fotos por página (30 por defecto, 100 como mucho)") @RequestParam(required = false)
            Integer limit,
            @Parameter(hidden = true) @AuthenticationPrincipal
            UUID userId) {
        var page = getAlbumUseCase
                .get(new GetAlbumQuery(eventId, userId, GalleryCursorCodec.decode(cursor), limit));
        return ResponseEntity.ok(AlbumResponse.from(page));
    }

    @Operation(summary = "Pedir subida de fotos y vídeos", description = "Reserva de 1 a 10 fotos o vídeos (MP4 de hasta 30 s) y devuelve una URL firmada por cada uno, en el mismo orden; los vídeos traen además la de su portada. Solo entre el inicio y el fin del plan y con fotos o vídeos recién hechos con la cámara de la app (capturedAt). Después: PUT de los bytes a uploadUrl (y de la portada a poster.uploadUrl) con las cabeceras indicadas y confirmar.")
    @ApiResponse(responseCode = "201", description = "Una subida por foto o vídeo")
    @ApiResponse(responseCode = "400", description = "Tipo, tamaño, duración, portada u hora (capturedAt) no válidos, o más de 10", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @ApiResponse(responseCode = "403", description = "No participas en el evento", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "404", description = "El evento no existe", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "409", description = "El álbum no está abierto (no ha empezado, ha terminado o está cancelado)", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "429", description = "Demasiadas subidas a medias o demasiadas peticiones seguidas", content = @Content(mediaType = "application/problem+json"))
    @PostMapping("/uploads")
    public ResponseEntity<List<PhotoUploadResponse>> requestUpload(@PathVariable
    UUID eventId, @Valid @RequestBody
    RequestPhotoUploadRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal
            UUID userId) {
        var tickets = requestPhotoUploadUseCase
                .request(new RequestPhotoUploadCommand(eventId, userId, request.toSpecs()));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(tickets.stream().map(PhotoUploadResponse::from).toList());
    }

    @Operation(summary = "Confirmar subida", description = "Después del PUT. El servidor comprueba que el fichero está y coincide con lo pedido (en un vídeo, también la portada y que dure como mucho 30 s leyendo el propio MP4) y entra en la galería. Repetirla devuelve lo mismo.")
    @ApiResponse(responseCode = "200", description = "Foto en la galería")
    @ApiResponse(responseCode = "400", description = "Medidas o blurHash no válidos", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @ApiResponse(responseCode = "403", description = "No participas en el evento", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "404", description = "La foto no existe o no es tuya", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "409", description = "El fichero (o la portada del vídeo) aún no ha llegado al almacén: reintenta", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "410", description = "La subida caducó: hay que pedirla otra vez", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "422", description = "Lo subido no coincide con lo pedido o el vídeo no es válido; se ha descartado", content = @Content(mediaType = "application/problem+json"))
    @PostMapping("/photos/{photoId}/confirm")
    public ResponseEntity<ConfirmedPhotoResponse> confirm(@PathVariable
    UUID eventId, @PathVariable
    UUID photoId, @Valid @RequestBody
    ConfirmPhotoUploadRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal
            UUID userId) {
        var photo = confirmPhotoUploadUseCase.confirm(new ConfirmPhotoUploadCommand(eventId, photoId, userId,
                request.width(), request.height(), request.blurHash()));
        return ResponseEntity.ok(ConfirmedPhotoResponse.from(photo));
    }

    @Operation(summary = "Borrar foto", description = "Quien la subió o un organizador.")
    @ApiResponse(responseCode = "204", description = "Foto borrada")
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @ApiResponse(responseCode = "403", description = "No participas o no puedes borrar esta foto", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "404", description = "La foto no existe", content = @Content(mediaType = "application/problem+json"))
    @DeleteMapping("/photos/{photoId}")
    public ResponseEntity<Void> delete(@PathVariable
    UUID eventId, @PathVariable
    UUID photoId,
            @Parameter(hidden = true) @AuthenticationPrincipal
            UUID userId) {
        deletePhotoUseCase.delete(new DeletePhotoCommand(eventId, photoId, userId));
        return ResponseEntity.noContent().build();
    }
}
