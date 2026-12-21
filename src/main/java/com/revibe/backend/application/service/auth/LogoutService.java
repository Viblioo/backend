package com.revibe.backend.application.service.auth;

import com.revibe.backend.application.ports.input.auth.LogoutUseCase;
import com.revibe.backend.application.ports.output.security.SessionPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class LogoutService implements LogoutUseCase {

    private final SessionPort sessions;

    @Override
    public void logout(String token) {
        sessions.revoke(token);
        log.info("Sesión cerrada (logout)");
    }
}
