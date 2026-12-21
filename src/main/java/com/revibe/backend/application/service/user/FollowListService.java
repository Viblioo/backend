package com.revibe.backend.application.service.user;

import com.revibe.backend.application.ports.input.user.FollowListItem;
import com.revibe.backend.application.ports.input.user.FollowListPage;
import com.revibe.backend.application.ports.input.user.FollowListQuery;
import com.revibe.backend.application.ports.input.user.FollowListUseCase;
import com.revibe.backend.application.ports.input.user.UserCardView;
import com.revibe.backend.application.ports.output.social.FollowCursor;
import com.revibe.backend.application.ports.output.social.FollowEntry;
import com.revibe.backend.application.ports.output.social.FollowQueryPort;
import com.revibe.backend.application.ports.output.social.FollowRepositoryPort;
import com.revibe.backend.application.ports.output.social.SocialGraphPort;
import com.revibe.backend.application.ports.output.storage.FileStoragePort;
import com.revibe.backend.application.ports.output.user.PublicUser;
import com.revibe.backend.application.ports.output.user.UserQueryPort;
import com.revibe.backend.domain.exception.PrivateProfileException;
import com.revibe.backend.domain.exception.UserNotFoundException;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class FollowListService implements FollowListUseCase {

    private final UserQueryPort userQuery;
    private final SocialGraphPort socialGraph;
    private final FollowRepositoryPort followRepository;
    private final FollowQueryPort followQuery;
    private final FileStoragePort fileStorage;

    @Override
    @Transactional(readOnly = true)
    public FollowListPage followers(FollowListQuery query) {
        int limit = checkAccess(query);
        return page(followQuery.findFollowers(query.userId(), query.viewerId(), query.after(), limit + 1), limit,
                query.viewerId());
    }

    @Override
    @Transactional(readOnly = true)
    public FollowListPage following(FollowListQuery query) {
        int limit = checkAccess(query);
        return page(followQuery.findFollowing(query.userId(), query.viewerId(), query.after(), limit + 1), limit,
                query.viewerId());
    }

    /** Mismas reglas que el perfil (404 con bloqueo) y, si la cuenta es privada, hay que seguirla. */
    private int checkAccess(FollowListQuery query) {
        PublicUser user = userQuery.findActive(query.userId()).orElseThrow(UserNotFoundException::new);
        boolean self = query.viewerId().equals(query.userId());
        if (!self) {
            if (socialGraph.isBlockedEitherWay(query.viewerId(), query.userId())) {
                throw new UserNotFoundException();
            }
            if (user.isPrivate() && !followRepository.exists(query.viewerId(), query.userId())) {
                throw new PrivateProfileException();
            }
        }
        return resolveLimit(query.limit());
    }

    static int resolveLimit(@Nullable
    Integer limit) {
        return limit == null ? DEFAULT_LIMIT : Math.clamp(limit, 1, MAX_LIMIT);
    }

    /** Se pide uno de más para saber si hay otra página sin hacer un COUNT. */
    private FollowListPage page(List<FollowEntry> rows, int limit, UUID viewerId) {
        boolean hasMore = rows.size() > limit;
        List<FollowEntry> page = hasMore ? rows.subList(0, limit) : rows;
        List<FollowListItem> items = page.stream()
                .map(row -> new FollowListItem(
                        new UserCardView(row.user(), fileStorage.getUrl(row.user().avatarKey())),
                        row.followedByViewer(), row.user().id().equals(viewerId), row.since()))
                .toList();
        FollowCursor next = null;
        if (hasMore) {
            FollowEntry last = page.getLast();
            next = new FollowCursor(last.since(), last.user().id());
        }
        return new FollowListPage(items, next);
    }
}
