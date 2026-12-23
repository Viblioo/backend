package com.revibe.backend.application.service.discovery;

import com.revibe.backend.application.ports.input.discovery.ExplorePage;
import com.revibe.backend.application.ports.input.discovery.ExplorePostsUseCase;
import com.revibe.backend.application.ports.output.discovery.PostDiscoveryQueryPort;
import com.revibe.backend.application.service.post.PostPhotos;
import com.revibe.backend.domain.model.Post;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Se pagina por posición y no por fecha como la feed: el orden depende de los likes. Si cambian mientras alguien baja,
 * una publicación puede repetirse o saltarse, que aquí no importa.
 */
@Service
@RequiredArgsConstructor
public class ExplorePostsService implements ExplorePostsUseCase {

    private final PostDiscoveryQueryPort discovery;
    private final PostPhotos postPhotos;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true)
    public ExplorePage explore(UUID viewerId, @Nullable
    Integer offset, @Nullable
    Integer limit) {
        int from = offset == null ? 0 : Math.clamp(offset, 0, MAX_OFFSET);
        int size = limit == null ? DEFAULT_LIMIT : Math.clamp(limit, 1, MAX_LIMIT);
        Instant now = Instant.now(clock);

        // Una de más para saber si hay otra página
        List<Post> rows = discovery.findExplore(viewerId, now.minus(MAX_AGE), now, from, size + 1);
        boolean hasMore = rows.size() > size && from + size <= MAX_OFFSET;
        List<Post> page = rows.size() > size ? rows.subList(0, size) : rows;
        return new ExplorePage(postPhotos.toViews(page, viewerId), hasMore ? from + size : null);
    }
}
