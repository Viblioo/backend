package com.revibe.backend.application.ports.input.user;

import com.revibe.backend.application.ports.output.social.FollowCursor;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Una página de seguidores o seguidos de {@code userId} vista por {@code viewerId}. */
public record FollowListQuery(UUID viewerId, UUID userId, @Nullable
FollowCursor after, @Nullable
Integer limit) {
}
