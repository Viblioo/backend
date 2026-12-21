package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import java.util.List;
import java.util.UUID;

/** Lista de ids de usuario (amigos, bloqueados...). Dentro de un objeto para poder añadir campos sin romper nada. */
public record UserIdsResponse(List<UUID> userIds) {
}
