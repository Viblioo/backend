package com.revibe.backend.application.ports.input.discovery;

import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public interface DiscoverUsersUseCase {

    int DEFAULT_LIMIT = 20;
    int MAX_LIMIT = 50;

    /**
     * Personas que {@code viewerId} podría querer seguir, mejores primero. {@code limit} null usa
     * {@link #DEFAULT_LIMIT}; se recorta a [1, {@link #MAX_LIMIT}].
     */
    List<SuggestedUserView> suggestUsers(UUID viewerId, @Nullable
    Integer limit);
}
