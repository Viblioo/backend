package com.revibe.backend.application.service.social;

import com.revibe.backend.application.ports.input.social.FollowOutcome;
import com.revibe.backend.application.ports.input.social.FollowStats;
import com.revibe.backend.application.ports.input.social.FollowUseCase;
import com.revibe.backend.application.ports.input.social.SocialTargetCommand;
import com.revibe.backend.application.ports.output.social.FollowRepositoryPort;
import com.revibe.backend.application.ports.output.social.FollowRequestRepositoryPort;
import com.revibe.backend.application.ports.output.user.UserRepositoryPort;
import com.revibe.backend.domain.exception.SocialRelationConflictException;
import com.revibe.backend.domain.exception.SocialRelationNotFoundException;
import com.revibe.backend.domain.model.FollowRequest;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class FollowService implements FollowUseCase {

    private final FollowRepositoryPort followRepository;
    private final FollowRequestRepositoryPort requestRepository;
    private final UserRepositoryPort userRepository;
    private final FollowGraph followGraph;
    private final SocialTargets targets;

    @Override
    @Transactional
    public FollowOutcome follow(SocialTargetCommand command) {
        UUID userId = command.userId();
        UUID targetId = command.targetId();
        targets.requireReachable(userId, targetId);

        if (followRepository.exists(userId, targetId)) {
            throw SocialRelationConflictException.alreadyFollowing();
        }

        if (userRepository.isPrivate(targetId)) {
            if (requestRepository.findPending(userId, targetId).isPresent()) {
                throw SocialRelationConflictException.requestAlreadySent();
            }
            requestRepository.save(FollowRequest.pending(userId, targetId));
            return FollowOutcome.REQUESTED;
        }

        followGraph.startFollowing(userId, targetId);
        return FollowOutcome.FOLLOWING;
    }

    @Override
    @Transactional
    public void unfollow(SocialTargetCommand command) {
        if (!followGraph.stopFollowing(command.userId(), command.targetId())) {
            throw SocialRelationNotFoundException.follow();
        }
    }

    @Override
    @Transactional
    public void removeFollower(SocialTargetCommand command) {
        if (!followGraph.stopFollowing(command.targetId(), command.userId())) {
            throw SocialRelationNotFoundException.follower();
        }
    }

    @Override
    public FollowStats stats(UUID userId) {
        return new FollowStats(followRepository.countFollowers(userId), followRepository.countFollowing(userId));
    }
}
