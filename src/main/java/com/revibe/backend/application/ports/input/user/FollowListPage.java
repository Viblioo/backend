package com.revibe.backend.application.ports.input.user;

import com.revibe.backend.application.ports.output.social.FollowCursor;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * @param next
 *            cursor de la página siguiente; null si no hay más
 */
public record FollowListPage(List<FollowListItem> items, @Nullable
FollowCursor next) {
}
