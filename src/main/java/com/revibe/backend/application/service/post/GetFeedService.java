package com.revibe.backend.application.service.post;

import com.revibe.backend.application.ports.input.post.FeedPage;
import com.revibe.backend.application.ports.input.post.GetFeedQuery;
import com.revibe.backend.application.ports.input.post.GetFeedUseCase;
import com.revibe.backend.application.ports.output.post.PostCursor;
import com.revibe.backend.application.ports.output.post.PostQueryPort;
import com.revibe.backend.domain.model.Post;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class GetFeedService implements GetFeedUseCase {

    private final PostQueryPort postQuery;
    private final PostPhotos postPhotos;
    private final int pageSizeDefault;
    private final int pageSizeMax;

    public GetFeedService(PostQueryPort postQuery, PostPhotos postPhotos,
            @Value("${revibe.feed.page-size-default:20}")
            int pageSizeDefault,
            @Value("${revibe.feed.page-size-max:50}")
            int pageSizeMax) {
        this.postQuery = postQuery;
        this.postPhotos = postPhotos;
        this.pageSizeDefault = pageSizeDefault;
        this.pageSizeMax = pageSizeMax;
    }

    @Override
    @Transactional(readOnly = true)
    public FeedPage get(GetFeedQuery query) {
        int limit = resolvePageSize(query.limit());
        // Una de más para saber si hay otra página sin hacer un COUNT
        List<Post> rows = postQuery.findFeed(query.userId(), query.after(), limit + 1);
        boolean hasMore = rows.size() > limit;
        List<Post> page = hasMore ? rows.subList(0, limit) : rows;

        // El cursor sale de la última fila leída, no de la última que se enseña: si toViews descarta alguna (su autor
        // dejó de estar activo entre las dos consultas) la página siguiente sigue empezando donde toca
        PostCursor next = null;
        if (hasMore) {
            Post last = page.getLast();
            next = new PostCursor(last.getCreatedAt(), last.getId());
        }
        return new FeedPage(postPhotos.toViews(page, query.userId()), next);
    }

    private int resolvePageSize(Integer requested) {
        if (requested == null || requested < 1) {
            return pageSizeDefault;
        }
        return Math.min(requested, pageSizeMax);
    }
}
