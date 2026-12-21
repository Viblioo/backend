package com.revibe.backend.application.ports.output.social;

import com.revibe.backend.domain.model.Follow;
import java.util.UUID;

public interface FollowRepositoryPort {

    Follow save(Follow follow);

    boolean exists(UUID followerId, UUID followedId);

    /** false si no le seguía. */
    boolean delete(UUID followerId, UUID followedId);

    /** Cuántos siguen a {@code userId}. */
    long countFollowers(UUID userId);

    /** A cuántos sigue {@code userId}. */
    long countFollowing(UUID userId);
}
