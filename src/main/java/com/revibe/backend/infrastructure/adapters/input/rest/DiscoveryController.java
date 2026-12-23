package com.revibe.backend.infrastructure.adapters.input.rest;

import com.revibe.backend.application.ports.input.discovery.DiscoverUsersUseCase;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.SuggestedUserResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Discovery", description = "Recomendaciones para el usuario de la sesión")
@RestController
@RequestMapping("/api/v1/discover")
@RequiredArgsConstructor
public class DiscoveryController {

    private final DiscoverUsersUseCase discoverUsers;

    @Operation(summary = "Personas que quizá conozcas", description = "Gente que te sigue, que ha estado en un plan "
            + "contigo o a la que siguen los que sigues, mejores primero. Si faltan, las cuentas públicas con más "
            + "seguidores. No sale nadie a quien ya sigas o hayas pedido seguir, ni con un bloqueo contigo, ni se "
            + "mezclan mayores y menores de edad.")
    @ApiResponse(responseCode = "200", description = "Las sugerencias (puede ser una lista vacía)")
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @GetMapping("/users")
    public List<SuggestedUserResponse> users(
            @Parameter(description = "Cuántas, de 1 a 50 (20 por defecto)") @RequestParam(required = false)
            Integer limit,
            @Parameter(hidden = true) @AuthenticationPrincipal
            UUID me) {
        return discoverUsers.suggestUsers(me, limit).stream().map(SuggestedUserResponse::from).toList();
    }
}
