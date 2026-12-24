package com.revibe.backend.application.ports.output.discovery;

import java.util.UUID;

/** Lo que cada usuario ha marcado como "No me interesa". Repetir una operación no hace nada. */
public interface DismissalPort {

    enum Target {
        USER, EVENT
    }

    void add(UUID userId, Target target, UUID targetId);

    void remove(UUID userId, Target target, UUID targetId);
}
