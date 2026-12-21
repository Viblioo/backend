package com.revibe.backend.application.ports.output.moderation;

import java.util.UUID;

public interface ModeratorPort {

    /** Si es moderador y su cuenta está activa. */
    boolean isModerator(UUID userId);
}
