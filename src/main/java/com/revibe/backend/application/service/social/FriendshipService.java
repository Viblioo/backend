package com.revibe.backend.application.service.social;

import com.revibe.backend.application.ports.input.social.FriendshipUseCase;
import com.revibe.backend.application.ports.output.social.FriendshipRepositoryPort;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class FriendshipService implements FriendshipUseCase {

    private final FriendshipRepositoryPort friendshipRepository;

    @Override
    public List<UUID> findFriends(UUID userId) {
        return friendshipRepository.findFriendIds(userId);
    }
}
