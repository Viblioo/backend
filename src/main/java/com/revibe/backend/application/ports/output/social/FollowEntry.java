package com.revibe.backend.application.ports.output.social;

import com.revibe.backend.application.ports.output.user.PublicUser;
import java.time.Instant;

/** Una fila de la lista: la otra persona, desde cuándo, y si quien mira la sigue. */
public record FollowEntry(PublicUser user, Instant since, boolean followedByViewer) {
}
