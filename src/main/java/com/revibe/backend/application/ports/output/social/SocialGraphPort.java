package com.revibe.backend.application.ports.output.social;

import java.util.UUID;

/** Consultas sobre relaciones entre usuarios (amistades y bloqueos) que necesitan otros casos de uso. */
public interface SocialGraphPort {

    /** true si {@code a} y {@code b} son amigos (el orden no importa). */
    boolean areFriends(UUID a, UUID b);

    /** true si alguno de los dos ha bloqueado al otro. */
    boolean isBlockedEitherWay(UUID a, UUID b);

    /** Todo lo que hay entre {@code viewerId} y {@code otherId}, visto desde {@code viewerId}, en una consulta. */
    Relationship relationship(UUID viewerId, UUID otherId);
}
