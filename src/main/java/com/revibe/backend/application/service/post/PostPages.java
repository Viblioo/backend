package com.revibe.backend.application.service.post;

import com.revibe.backend.application.ports.input.post.FeedPage;
import com.revibe.backend.application.ports.output.post.PostCursor;
import com.revibe.backend.domain.model.Post;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Component;

/** Lo que comparten los listados de publicaciones (la feed y las de un usuario): tamaño de página y cursor. */
@Component
public class PostPages {

    private final PostPhotos postPhotos;
    private final int pageSizeDefault;
    private final int pageSizeMax;

    public PostPages(PostPhotos postPhotos,
            @Value("${revibe.feed.page-size-default:20}")
            int pageSizeDefault,
            @Value("${revibe.feed.page-size-max:50}")
            int pageSizeMax) {
        this.postPhotos = postPhotos;
        this.pageSizeDefault = pageSizeDefault;
        this.pageSizeMax = pageSizeMax;
    }

    int resolveSize(@Nullable
    Integer requested) {
        if (requested == null || requested < 1) {
            return pageSizeDefault;
        }
        return Math.min(requested, pageSizeMax);
    }

    /**
     * Monta la página a partir de {@code rows}, leídas con una de más que {@code size} para saber si hay otra página
     * sin hacer un COUNT.
     */
    FeedPage toPage(List<Post> rows, int size, UUID viewerId) {
        boolean hasMore = rows.size() > size;
        List<Post> page = hasMore ? rows.subList(0, size) : rows;

        // El cursor sale de la última fila leída, no de la última que se enseña: si toViews descarta alguna (su autor
        // dejó de estar activo entre las dos consultas) la página siguiente sigue empezando donde toca
        PostCursor next = null;
        if (hasMore) {
            Post last = page.getLast();
            next = new PostCursor(last.getCreatedAt(), last.getId());
        }
        return new FeedPage(postPhotos.toViews(page, viewerId), next);
    }
}
