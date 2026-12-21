package com.revibe.backend.application.service.post;

import com.revibe.backend.application.ports.input.post.LikePostUseCase;
import com.revibe.backend.application.ports.input.post.PostLikeView;
import com.revibe.backend.application.ports.output.post.PostLikePort;
import com.revibe.backend.application.ports.output.post.PostStats;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class LikePostService implements LikePostUseCase {

    private final PostAccess access;
    private final PostLikePort postLikes;

    @Override
    @Transactional
    public PostLikeView like(UUID postId, UUID userId) {
        access.requireVisible(postId, userId);
        postLikes.like(postId, userId);
        log.debug("{} da like a la publicación {}", userId, postId);
        return current(postId, userId);
    }

    @Override
    @Transactional
    public PostLikeView unlike(UUID postId, UUID userId) {
        // También hace falta verla: si no, quitar el like serviría para saber si una publicación existe
        access.requireVisible(postId, userId);
        postLikes.unlike(postId, userId);
        log.debug("{} quita el like a la publicación {}", userId, postId);
        return current(postId, userId);
    }

    private PostLikeView current(UUID postId, UUID userId) {
        PostStats stats = postLikes.findStats(List.of(postId), userId).getOrDefault(postId, PostStats.NONE);
        return new PostLikeView(stats.likeCount(), stats.likedByMe());
    }
}
