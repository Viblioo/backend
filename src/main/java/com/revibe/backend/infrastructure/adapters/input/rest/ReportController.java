package com.revibe.backend.infrastructure.adapters.input.rest;

import com.revibe.backend.application.ports.input.moderation.ReportUseCase;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.ReportRequest;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.ReportResponse;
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
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Moderation", description = "Denuncias")
@RestController
@RequestMapping("/api/v1/reports")
@RequiredArgsConstructor
public class ReportController {

    private final ReportUseCase reportUseCase;

    @Operation(summary = "Denunciar", description = "Denuncia una persona, un plan, una foto del álbum, una "
            + "publicación o uno de sus comentarios, si puedes verlo. Los mensajes del chat no se denuncian. "
            + "Si ya tienes una denuncia abierta sobre lo mismo, devuelve esa.")
    @ApiResponse(responseCode = "201", description = "Denuncia registrada")
    @ApiResponse(responseCode = "200", description = "Ya la habías denunciado y sigue abierta")
    @ApiResponse(responseCode = "400", description = "Datos no válidos (campo errors), o es algo tuyo", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @ApiResponse(responseCode = "404", description = "No existe o no puedes verlo", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "429", description = "Más de 20 denuncias en una hora", content = @Content(mediaType = "application/problem+json"))
    @PostMapping
    public ResponseEntity<ReportResponse> report(@Parameter(hidden = true) @AuthenticationPrincipal
    UUID me,
            @Valid @RequestBody
            ReportRequest request) {
        var result = reportUseCase.report(request.toCommand(me));
        return ResponseEntity.status(result.created() ? HttpStatus.CREATED : HttpStatus.OK)
                .body(ReportResponse.from(result));
    }
}
