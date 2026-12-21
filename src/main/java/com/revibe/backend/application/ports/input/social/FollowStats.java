package com.revibe.backend.application.ports.input.social;

/** followers: cuántos le siguen. following: a cuántos sigue. */
public record FollowStats(long followers, long following) {
}
