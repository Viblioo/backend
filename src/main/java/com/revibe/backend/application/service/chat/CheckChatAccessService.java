package com.revibe.backend.application.service.chat;

import com.revibe.backend.application.ports.input.chat.CheckChatAccessUseCase;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CheckChatAccessService implements CheckChatAccessUseCase {

    private final ChatAccessChecker accessChecker;

    @Override
    @Transactional(readOnly = true)
    public void checkAccess(UUID eventId, UUID userId) {
        accessChecker.check(eventId, userId);
    }
}
