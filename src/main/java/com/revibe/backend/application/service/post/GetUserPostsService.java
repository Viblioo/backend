package com.revibe.backend.application.service.post;

import com.revibe.backend.application.ports.input.post.FeedPage;
import com.revibe.backend.application.ports.input.post.GetUserPostsQuery;
import com.revibe.backend.application.ports.input.post.GetUserPostsUseCase;
import com.revibe.backend.application.ports.output.post.PostQueryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class GetUserPostsService implements GetUserPostsUseCase {

    private final PostAccess access;
    private final PostQueryPort postQuery;
    private final PostPages postPages;

    @Override
    @Transactional(readOnly = true)
    public FeedPage get(GetUserPostsQuery query) {
        access.requireAuthorVisible(query.userId(), query.viewerId());
        int size = postPages.resolveSize(query.limit());
        return postPages.toPage(postQuery.findByAuthor(query.userId(), query.after(), size + 1), size,
                query.viewerId());
    }
}
