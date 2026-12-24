package com.revibe.backend.application.ports.output.discovery;

import com.revibe.backend.application.ports.output.user.PublicUser;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * A quién se puede sugerir seguir. Nunca salen el propio viewer, cuentas no activas, gente que ha descartado, a la que
 * ya sigue o ha pedido seguir, ni nadie con un bloqueo con él. Tampoco se mezclan mayores y menores de edad: mayor es
 * quien nació en {@code adultsBornUntil} o antes.
 */
public interface UserDiscoveryQueryPort {

    /** Los de {@code userIds} que se le pueden sugerir, sin orden. */
    List<PublicUser> findSuggestable(UUID viewerId, Collection<UUID> userIds, LocalDate adultsBornUntil);

    /** Cuentas públicas con más seguidores, sin las de {@code excluded}. Para quien aún no conoce a nadie. */
    List<PublicUser> findPopular(UUID viewerId, Collection<UUID> excluded, LocalDate adultsBornUntil, int limit);

    /** Los de {@code eventIds} que no se cancelaron, ya han empezado y a los que fue {@code viewerId}. */
    List<PastPlan> findPastPlans(UUID viewerId, Collection<UUID> eventIds, Instant now);
}
