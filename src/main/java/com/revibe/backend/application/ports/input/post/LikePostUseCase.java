package com.revibe.backend.application.ports.input.post;

import java.util.UUID;

/** Dar y quitar like. Los dos son idempotentes: repetirlos no cambia nada. */
public interface LikePostUseCase {

    PostLikeView like(UUID postId, UUID userId);

    PostLikeView unlike(UUID postId, UUID userId);
}
