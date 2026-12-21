package com.revibe.backend.application.service.user;

import com.revibe.backend.application.ports.input.user.MyProfileView;
import com.revibe.backend.application.ports.input.user.UpdateProfileCommand;
import com.revibe.backend.application.ports.input.user.UpdateProfileUseCase;
import com.revibe.backend.application.ports.output.user.UserRepositoryPort;
import com.revibe.backend.domain.exception.UserAlreadyExistsException;
import com.revibe.backend.domain.exception.UsernameChangeTooSoonException;
import com.revibe.backend.domain.model.ProfileRules;
import com.revibe.backend.domain.model.User;
import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class UpdateProfileService implements UpdateProfileUseCase {

    private final MyProfiles myProfiles;
    private final UserRepositoryPort userRepository;
    private final Clock clock;

    @Override
    @Transactional
    public MyProfileView update(UpdateProfileCommand command) {
        // Bloqueado: dos PATCH a la vez no pueden saltarse los 14 días entre cambios de username
        User user = myProfiles.requireForUpdate(command.userId());
        Instant now = Instant.now(clock);

        // Se valida todo antes de escribir nada: o se aplica el PATCH entero o nada
        String firstName = command.firstName() != null
                ? ProfileRules.firstName(command.firstName())
                : user.getFirstName();
        String lastName = command.lastName() != null ? ProfileRules.lastName(command.lastName()) : user.getLastName();
        String bio = command.bio() != null ? ProfileRules.bio(command.bio()) : user.getBio();
        String username = command.username() != null ? ProfileRules.username(command.username()) : null;
        boolean usernameChanges = username != null && !username.equals(user.getUsername().toLowerCase(Locale.ROOT));

        if (usernameChanges) {
            Instant next = ProfileRules.nextUsernameChange(user.getUsernameChangedAt(), now);
            if (next != null) {
                throw new UsernameChangeTooSoonException(next);
            }
            // Antes del UPDATE para dar 409 limpio; la UNIQUE sigue cubriendo la carrera entre dos usuarios
            if (userRepository.existsByUsername(username)) {
                throw new UserAlreadyExistsException(UserAlreadyExistsException.Field.USERNAME);
            }
            userRepository.updateUsername(user.getId(), username, now);
            log.info("{} cambia su username", user.getId());
        }
        userRepository.updateProfile(user.getId(), firstName, lastName, bio);
        log.info("Perfil de {} actualizado", user.getId());

        return myProfiles.view(user.getId());
    }
}
