package com.revibe.backend.application.service.user;

import com.revibe.backend.application.ports.input.user.ChangeVisibilityCommand;
import com.revibe.backend.application.ports.input.user.ChangeVisibilityUseCase;
import com.revibe.backend.application.ports.output.user.UserRepositoryPort;
import com.revibe.backend.domain.exception.UserNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ChangeVsibilityService implements ChangeVisibilityUseCase {

    private final UserRepositoryPort repository;

    @Override
    @Transactional // el update es @Modifying: sin transacción lanza TransactionRequiredException
    public void changeVisibility(ChangeVisibilityCommand command) {
        if (!repository.updateIsPrivate(command.userId(), command.isPrivate())) {
            throw new UserNotFoundException();
        }
    }
}
