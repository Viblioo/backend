package com.revibe.backend.application.service.discovery;

import com.revibe.backend.application.ports.input.discovery.DismissSuggestionUseCase;
import com.revibe.backend.application.ports.input.event.GetEventQuery;
import com.revibe.backend.application.ports.input.event.GetEventUseCase;
import com.revibe.backend.application.ports.output.discovery.DismissalPort;
import com.revibe.backend.application.ports.output.discovery.DismissalPort.Target;
import com.revibe.backend.application.ports.output.social.SocialGraphPort;
import com.revibe.backend.application.ports.output.user.UserQueryPort;
import com.revibe.backend.domain.exception.UserNotFoundException;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class DismissSuggestionService implements DismissSuggestionUseCase {

    private final DismissalPort dismissals;
    private final UserQueryPort userQuery;
    private final SocialGraphPort socialGraph;
    private final GetEventUseCase getEvent;

    @Override
    @Transactional
    public void dismissUser(UUID viewerId, UUID userId) {
        if (userQuery.findActive(userId).isEmpty() || socialGraph.isBlockedEitherWay(viewerId, userId)) {
            throw new UserNotFoundException();
        }
        dismissals.add(viewerId, Target.USER, userId);
    }

    @Override
    @Transactional
    public void restoreUser(UUID viewerId, UUID userId) {
        dismissals.remove(viewerId, Target.USER, userId);
    }

    @Override
    @Transactional
    public void dismissEvent(UUID viewerId, UUID eventId) {
        getEvent.get(new GetEventQuery(eventId, viewerId)); // 404 si no puede verlo
        dismissals.add(viewerId, Target.EVENT, eventId);
    }

    @Override
    @Transactional
    public void restoreEvent(UUID viewerId, UUID eventId) {
        dismissals.remove(viewerId, Target.EVENT, eventId);
    }
}
