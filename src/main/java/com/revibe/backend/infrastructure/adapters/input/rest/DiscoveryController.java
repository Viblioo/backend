package com.revibe.backend.infrastructure.adapters.input.rest;

import com.revibe.backend.application.ports.input.discovery.DiscoverEventsQuery;
import com.revibe.backend.application.ports.input.discovery.DiscoverEventsUseCase;
import com.revibe.backend.application.ports.input.discovery.DiscoverUsersUseCase;
import com.revibe.backend.application.ports.input.discovery.DismissSuggestionUseCase;
import com.revibe.backend.application.ports.input.discovery.ExplorePostsUseCase;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.ExploreResponse;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.SuggestedEventResponse;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.SuggestedUserResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Discovery", description = "Recomendaciones para el usuario de la sesión")
@RestController
@RequestMapping("/api/v1/discover")
@RequiredArgsConstructor
public class DiscoveryController {

    private final DiscoverUsersUseCase discoverUsers;
    private final DiscoverEventsUseCase discoverEvents;
    private final ExplorePostsUseCase explorePosts;
    private final DismissSuggestionUseCase dismissSuggestion;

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

    @Operation(summary = "Planes recomendados", description = "Planes sin empezar y con sitio a los que te puedes unir: "
            + "públicos, o de solo amigos si lo organiza un amigo. Primero a los que van tus amigos, los cercanos, los de "
            + "las categorías a las que sueles ir y los que empiezan pronto. Con lat y lon, solo los de dentro del radio. "
            + "No salen los tuyos, ni en los que ya estás, te han invitado, has rechazado o dejado, ni con bloqueos.")
    @ApiResponse(responseCode = "200", description = "Los planes (puede ser una lista vacía)")
    @ApiResponse(responseCode = "400", description = "Coordenadas o radio no válidos, o solo una de las dos", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @GetMapping("/events")
    public List<SuggestedEventResponse> events(
            @Parameter(description = "Latitud desde la que buscar") @RequestParam(required = false)
            Double lat,
            @Parameter(description = "Longitud desde la que buscar") @RequestParam(required = false)
            Double lon,
            @Parameter(description = "Radio en km, 500 como mucho (25 por defecto)") @RequestParam(required = false)
            Double radiusKm,
            @Parameter(description = "Cuántos, de 1 a 50 (20 por defecto)") @RequestParam(required = false)
            Integer limit,
            @Parameter(hidden = true) @AuthenticationPrincipal
            UUID me) {
        return discoverEvents.recommend(new DiscoverEventsQuery(me, lat, lon, radiusKm, limit))
                .stream()
                .map(SuggestedEventResponse::from)
                .toList();
    }

    @Operation(summary = "Planes de tus amigos", description = "Planes de los próximos 7 días a los que va algún amigo "
            + "(también los que organiza) y a los que te puedes unir, por fecha de inicio. No salen los que ya han "
            + "empezado, porque no te puedes unir, ni aquellos con los que ya tienes relación.")
    @ApiResponse(responseCode = "200", description = "Los planes (puede ser una lista vacía)")
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @GetMapping("/friends-plans")
    public List<SuggestedEventResponse> friendsPlans(
            @Parameter(description = "Cuántos, de 1 a 50 (20 por defecto)") @RequestParam(required = false)
            Integer limit,
            @Parameter(hidden = true) @AuthenticationPrincipal
            UUID me) {
        return discoverEvents.friendsPlans(me, limit).stream().map(SuggestedEventResponse::from).toList();
    }

    @Operation(summary = "Explorar publicaciones", description = "Publicaciones de los últimos 30 días de cuentas públicas "
            + "que no sigues. Primero las que más gustan y más se comentan, con ventaja para las recientes y las de "
            + "gente a la que siguen los que sigues. No salen las tuyas, ni con bloqueos, ni las que se han quedado sin "
            + "fotos. Como el orden cambia con los likes, entre dos páginas se puede repetir alguna.")
    @ApiResponse(responseCode = "200", description = "Una página de publicaciones")
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @GetMapping("/posts")
    public ExploreResponse posts(
            @Parameter(description = "nextOffset de la página anterior") @RequestParam(required = false)
            Integer offset,
            @Parameter(description = "Cuántas por página, de 1 a 50 (20 por defecto)") @RequestParam(required = false)
            Integer limit,
            @Parameter(hidden = true) @AuthenticationPrincipal
            UUID me) {
        return ExploreResponse.from(explorePosts.explore(me, offset, limit));
    }

    @Operation(summary = "No me interesa esta persona", description = "Deja de salir en tus sugerencias. Solo eso: la "
            + "puedes seguir encontrando y siguiendo. Repetirlo no hace nada.")
    @ApiResponse(responseCode = "204", description = "Descartada")
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @ApiResponse(responseCode = "404", description = "No existe, no está activa o hay un bloqueo", content = @Content(mediaType = "application/problem+json"))
    @PostMapping("/users/{userId}/dismiss")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void dismissUser(@PathVariable
    UUID userId,
            @Parameter(hidden = true) @AuthenticationPrincipal
            UUID me) {
        dismissSuggestion.dismissUser(me, userId);
    }

    @Operation(summary = "Deshacer No me interesa (persona)", description = "Puede volver a salir en tus sugerencias.")
    @ApiResponse(responseCode = "204", description = "Ya no está descartada")
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @DeleteMapping("/users/{userId}/dismiss")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void restoreUser(@PathVariable
    UUID userId,
            @Parameter(hidden = true) @AuthenticationPrincipal
            UUID me) {
        dismissSuggestion.restoreUser(me, userId);
    }

    @Operation(summary = "No me interesa este plan", description = "Deja de salir en planes recomendados y en planes de tus "
            + "amigos. En el mapa sigue saliendo. Repetirlo no hace nada.")
    @ApiResponse(responseCode = "204", description = "Descartado")
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @ApiResponse(responseCode = "404", description = "No existe o no puedes verlo", content = @Content(mediaType = "application/problem+json"))
    @PostMapping("/events/{eventId}/dismiss")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void dismissEvent(@PathVariable
    UUID eventId,
            @Parameter(hidden = true) @AuthenticationPrincipal
            UUID me) {
        dismissSuggestion.dismissEvent(me, eventId);
    }

    @Operation(summary = "Deshacer No me interesa (plan)", description = "Puede volver a salir en tus recomendaciones.")
    @ApiResponse(responseCode = "204", description = "Ya no está descartado")
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @DeleteMapping("/events/{eventId}/dismiss")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void restoreEvent(@PathVariable
    UUID eventId,
            @Parameter(hidden = true) @AuthenticationPrincipal
            UUID me) {
        dismissSuggestion.restoreEvent(me, eventId);
    }
}
