package com.revibe.backend.application.service.user;

import com.revibe.backend.application.ports.input.social.FollowRequestUseCase;
import com.revibe.backend.application.ports.input.user.ChangeVisibilityCommand;
import com.revibe.backend.application.ports.input.user.ChangeVisibilityUseCase;
import com.revibe.backend.application.ports.output.user.UserRepositoryPort;
import com.revibe.backend.domain.exception.UserNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class ChangeVsibilityService implements ChangeVisibilityUseCase {

    private final UserRepositoryPort repository;
    private final FollowRequestUseCase followRequests;

    @Override
    @Transactional // el update es @Modifying: sin transacción lanza TransactionRequiredException
    public void changeVisibility(ChangeVisibilityCommand command) {
        if (!repository.updateIsPrivate(command.userId(), command.isPrivate())) {
            throw new UserNotFoundException();
        }
        // Cuenta pública: las solicitudes pendientes pasan a follows, en la misma transacción
        if (!command.isPrivate()) {
            followRequests.acceptAllReceived(command.userId());
        }
        log.info("Cuenta {} ahora {}", command.userId(), command.isPrivate() ? "privada" : "pública");
    }
}
