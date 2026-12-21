package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import com.revibe.backend.application.ports.input.user.FollowListItem;
import com.revibe.backend.application.ports.input.user.FollowListPage;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** Una página de seguidores o seguidos. */
public record FollowListResponse(List<Item> items,
        @Schema(description = "Pásalo como cursor para la página siguiente; null si no hay más")
        String nextCursor) {

    /**
     * @param followedByMe
     *            ya la sigues: el botón dice Siguiendo
     * @param isMe
     *            eres tú: sin botón
     */
    public record Item(UserCardResponse user, boolean followedByMe, boolean isMe, Instant since) {

        static Item from(FollowListItem item) {
            return new Item(UserCardResponse.from(item.user()), item.followedByViewer(), item.isViewer(),
                    item.since());
        }
    }

    public static FollowListResponse from(FollowListPage page, @Nullable
    String nextCursor) {
        return new FollowListResponse(page.items().stream().map(Item::from).toList(), nextCursor);
    }
}
