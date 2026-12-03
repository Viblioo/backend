package com.revibe.backend.application.ports.output.event;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Lecturas de eventos para listarlos (mapa), con SQL a mano porque cruzan el grafo social. */
public interface EventQueryPort {

    /**
     * Eventos activos y sin terminar que {@code viewerId} puede ver en el mapa, por fecha de inicio. Entran los suyos,
     * aquellos en los que está, ha pedido entrar o le han invitado, los públicos de alguien al que sigue o que le sigue
     * o de un amigo, y los de solo amigos de un amigo. Nunca si hay un bloqueo con el owner en cualquier sentido. Un
     * evento sin fecha de fin se da por terminado 12 horas después de empezar.
     */
    List<EventListItem> findVisibleForMap(UUID viewerId, Instant now, int limit);
}
