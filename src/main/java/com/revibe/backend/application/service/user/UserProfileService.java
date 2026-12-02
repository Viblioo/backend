package com.revibe.backend.application.service.user;

import com.revibe.backend.application.ports.input.user.UserCardView;
import com.revibe.backend.application.ports.input.user.UserProfileUseCase;
import com.revibe.backend.application.ports.input.user.UserProfileView;
import com.revibe.backend.application.ports.output.social.FollowRepositoryPort;
import com.revibe.backend.application.ports.output.social.Relationship;
import com.revibe.backend.application.ports.output.social.SocialGraphPort;
import com.revibe.backend.application.ports.output.storage.FileStoragePort;
import com.revibe.backend.application.ports.output.user.PublicUser;
import com.revibe.backend.application.ports.output.user.UserQueryPort;
import com.revibe.backend.domain.exception.InvalidUserDataException;
import com.revibe.backend.domain.exception.UserNotFoundException;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UserProfileService implements UserProfileUseCase {

    private final UserQueryPort userQuery;
    private final SocialGraphPort socialGraph;
    private final FollowRepositoryPort followRepository;
    private final FileStoragePort fileStorage;

    @Override
    @Transactional(readOnly = true)
    public UserProfileView getProfile(UUID viewerId, UUID userId) {
        PublicUser user = userQuery.findActive(userId).orElseThrow(UserNotFoundException::new);

        Relationship relationship = null;
        if (!viewerId.equals(userId)) {
            relationship = socialGraph.relationship(viewerId, userId);
            // Igual que si no existiera: no se revela quién te ha bloqueado
            if (relationship.blockedBy()) {
                throw new UserNotFoundException();
            }
        }

        return new UserProfileView(user, fileStorage.getUrl(user.avatarKey()), followRepository.countFollowers(userId),
                followRepository.countFollowing(userId), relationship);
    }

    @Override
    @Transactional(readOnly = true)
    public List<UserCardView> search(UUID viewerId, String query, Integer limit) {
        String text = query == null ? "" : query.strip();
        if (text.length() < MIN_QUERY_LENGTH) {
            throw new InvalidUserDataException("q", "Escribe al menos " + MIN_QUERY_LENGTH + " caracteres");
        }
        int size = limit == null ? DEFAULT_SEARCH_LIMIT : Math.clamp(limit, 1, MAX_SEARCH_LIMIT);

        return userQuery.search(viewerId, text, size)
                .stream()
                .map(user -> new UserCardView(user, fileStorage.getUrl(user.avatarKey())))
                .toList();
    }
}
