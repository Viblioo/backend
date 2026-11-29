package com.revibe.backend.application.service;

import com.revibe.backend.application.ports.input.ChangeVisibilityCommand;
import com.revibe.backend.application.ports.input.ChangeVisibilityUseCase;
import com.revibe.backend.application.ports.output.UserRepositoryPort;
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
