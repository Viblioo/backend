package com.revibe.backend.application.service.account;

import com.revibe.backend.application.ports.input.account.SessionView;
import com.revibe.backend.application.ports.input.account.SessionsUseCase;
import com.revibe.backend.application.ports.output.security.SessionPort;
import com.revibe.backend.domain.exception.SessionNotFoundException;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class SessionsService implements SessionsUseCase {

    private final SessionPort sessions;

    @Override
    public List<SessionView> list(UUID userId, String currentToken) {
        String current = sessions.idOf(currentToken);
        return sessions.list(userId).stream().map(s -> new SessionView(s, s.id().equals(current))).toList();
    }

    @Override
    public void revoke(UUID userId, String sessionId) {
        if (!sessions.revokeById(userId, sessionId)) {
            throw new SessionNotFoundException();
        }
        log.info("Sesión {} de {} cerrada desde otro dispositivo", sessionId, userId);
    }

    @Override
    public void revokeOthers(UUID userId, String currentToken) {
        sessions.revokeOthers(userId, currentToken);
        log.info("Cerradas las demás sesiones de {}", userId);
    }
}
