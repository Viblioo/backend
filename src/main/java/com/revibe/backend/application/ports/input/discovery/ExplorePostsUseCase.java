package com.revibe.backend.application.ports.input.discovery;

import java.time.Duration;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public interface ExplorePostsUseCase {

    int DEFAULT_LIMIT = 20;
    int MAX_LIMIT = 50;
    /** Hasta dónde se puede bajar. */
    int MAX_OFFSET = 1000;
    Duration MAX_AGE = Duration.ofDays(30);

    /**
     * Publicaciones de los últimos {@link #MAX_AGE} de gente que {@code viewerId} no conoce. {@code limit} se recorta a
     * [1, {@link #MAX_LIMIT}] y {@code offset} a [0, {@link #MAX_OFFSET}].
     */
    ExplorePage explore(UUID viewerId, @Nullable
    Integer offset, @Nullable
    Integer limit);
}
