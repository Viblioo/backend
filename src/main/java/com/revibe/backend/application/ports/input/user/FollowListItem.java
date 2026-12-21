package com.revibe.backend.application.ports.input.user;

import java.time.Instant;

/**
 * Una persona de la lista.
 *
 * @param followedByViewer
 *            quien mira ya la sigue (para pintar Seguir / Siguiendo)
 * @param since
 *            desde cuándo sigue o es seguida
 */
public record FollowListItem(UserCardView user, boolean followedByViewer, boolean isViewer, Instant since) {
}
