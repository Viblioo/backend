package com.revibe.backend.application.ports.input.user;

import java.util.List;
import java.util.UUID;

public interface UserProfileUseCase {

    /** Longitud mínima del texto de búsqueda (sin espacios a los lados). */
    int MIN_QUERY_LENGTH = 2;
    int DEFAULT_SEARCH_LIMIT = 20;
    int MAX_SEARCH_LIMIT = 50;

    /**
     * Perfil de {@code userId} visto por {@code viewerId}, con contadores y la relación entre los dos. 404 si no
     * existe, no está activo o ha bloqueado al viewer. Si es el viewer quien le ha bloqueado sí se ve (para poder
     * desbloquearle).
     */
    UserProfileView getProfile(UUID viewerId, UUID userId);

    /**
     * Busca usuarios activos por username o nombre. Sin el propio viewer ni nadie con un bloqueo con él. 400 si el
     * texto tiene menos de {@link #MIN_QUERY_LENGTH} caracteres. {@code limit} null usa {@link #DEFAULT_SEARCH_LIMIT};
     * se recorta a [1, {@link #MAX_SEARCH_LIMIT}].
     */
    List<UserCardView> search(UUID viewerId, String query, Integer limit);
}
