package com.revibe.backend.application.ports.output.post;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;

/** Likes de publicaciones y los recuentos que se enseñan con cada una. */
public interface PostLikePort {

    /** Da like. false si ya lo tenía: dar like dos veces no cuenta dos. */
    boolean like(UUID postId, UUID userId);

    /** Quita el like. false si no lo tenía. */
    boolean unlike(UUID postId, UUID userId);

    /**
     * Likes, comentarios y si {@code viewerId} le ha dado like, de cada publicación, en una consulta. Una publicación
     * que no exista no viene en el mapa. Mapa vacío si {@code postIds} está vacía.
     */
    Map<UUID, PostStats> findStats(Collection<UUID> postIds, UUID viewerId);
}
