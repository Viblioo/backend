package com.revibe.backend.application.ports.output.user;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Lecturas de usuarios para mostrarlos a otros (perfil y búsqueda). Solo usuarios ACTIVE. */
public interface UserQueryPort {

    /** El usuario si está ACTIVE. */
    Optional<PublicUser> findActive(UUID userId);

    /**
     * Usuarios ACTIVE cuyo username o nombre contiene {@code text} (sin distinguir mayúsculas), sin {@code viewerId} y
     * sin nadie con un bloqueo con él en ningún sentido. Primero el username exacto, luego los que empiezan por el
     * texto, luego el resto; dentro de cada grupo por username.
     */
    List<PublicUser> search(UUID viewerId, String text, int limit);

    /** Los usuarios ACTIVE de la lista, en una consulta. Lista vacía si {@code userIds} está vacía. */
    List<PublicUser> findActiveByIds(Collection<UUID> userIds);

    /** Los usuarios ACTIVE con esos username, sin distinguir mayúsculas. Los que no existen no vienen. */
    List<PublicUser> findActiveByUsernames(Collection<String> usernames);
}
