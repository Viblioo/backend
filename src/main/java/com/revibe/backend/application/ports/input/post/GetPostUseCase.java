package com.revibe.backend.application.ports.input.post;

import java.util.UUID;

public interface GetPostUseCase {

    /** La publicación si {@code userId} puede verla; si no, PostNotFoundException (no se revela que existe). */
    PostView get(UUID postId, UUID userId);
}
