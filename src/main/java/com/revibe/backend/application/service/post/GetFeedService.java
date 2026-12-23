package com.revibe.backend.application.service.post;

import com.revibe.backend.application.ports.input.post.FeedPage;
import com.revibe.backend.application.ports.input.post.GetFeedQuery;
import com.revibe.backend.application.ports.input.post.GetFeedUseCase;
import com.revibe.backend.application.ports.output.post.PostQueryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class GetFeedService implements GetFeedUseCase {

    private final PostQueryPort postQuery;
    private final PostPages postPages;

    @Override
    @Transactional(readOnly = true)
    public FeedPage get(GetFeedQuery query) {
        int size = postPages.resolveSize(query.limit());
        return postPages.toPage(postQuery.findFeed(query.userId(), query.after(), size + 1), size, query.userId());
    }
}
