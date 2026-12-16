package com.revibe.backend.application.service.post;

import com.revibe.backend.application.ports.input.post.GetPostUseCase;
import com.revibe.backend.application.ports.input.post.PostView;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class GetPostService implements GetPostUseCase {

    private final PostAccess access;
    private final PostPhotos postPhotos;

    @Override
    @Transactional(readOnly = true)
    public PostView get(UUID postId, UUID userId) {
        return postPhotos.toView(access.requireVisible(postId, userId), userId);
    }
}
