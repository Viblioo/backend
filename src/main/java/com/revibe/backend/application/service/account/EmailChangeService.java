package com.revibe.backend.application.service.account;

import com.revibe.backend.application.event.EmailChangeCodeRequestedEvent;
import com.revibe.backend.application.event.EmailChangedEvent;
import com.revibe.backend.application.ports.input.account.EmailChangeUseCase;
import com.revibe.backend.application.ports.output.auth.EmailChangeCodePort;
import com.revibe.backend.application.ports.output.security.RateLimit;
import com.revibe.backend.application.ports.output.security.RateLimiterPort;
import com.revibe.backend.application.ports.output.user.UserRepositoryPort;
import com.revibe.backend.application.service.user.MyProfiles;
import com.revibe.backend.domain.exception.InvalidUserDataException;
import com.revibe.backend.domain.exception.TooManyRequestsException;
import com.revibe.backend.domain.exception.UserAlreadyExistsException;
import com.revibe.backend.domain.model.User;
import java.time.Clock;
import java.util.Locale;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class EmailChangeService implements EmailChangeUseCase {

    private static final int EMAIL_MAX = 254;

    private final MyProfiles myProfiles;
    private final UserRepositoryPort userRepository;
    private final PasswordConfirmation passwordConfirmation;
    private final EmailChangeCodePort codes;
    private final RateLimiterPort rateLimiter;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true)
    public void request(UUID userId, String newEmail, String password) {
        User user = myProfiles.require(userId);
        passwordConfirmation.check(user, password);

        String email = normalize(newEmail);
        if (email.equalsIgnoreCase(user.getEmail())) {
            throw new InvalidUserDataException("email", "Ya es tu email");
        }
        if (userRepository.existsByEmail(email)) {
            throw new UserAlreadyExistsException(UserAlreadyExistsException.Field.EMAIL);
        }
        // Que no se pueda usar para llenar de correos la bandeja de otro
        rateLimiter.tryAcquire(RateLimit.EMAIL_REQUESTS_PER_ADDRESS, "email-change:" + email).ifPresent(wait -> {
            throw new TooManyRequestsException(wait);
        });

        String code = codes.create(userId, email);
        events.publishEvent(new EmailChangeCodeRequestedEvent(email, code));
        log.info("Cambio de email pedido por {}: código enviado a la dirección nueva", userId);
    }

    @Override
    @Transactional
    public String confirm(UUID userId, String code) {
        User user = myProfiles.requireForUpdate(userId);
        String email = codes.verify(userId, code == null ? "" : code.strip())
                .orElseThrow(() -> new InvalidUserDataException("code", "El código no es correcto o ha caducado"));

        // Si entre medias otra cuenta se ha quedado con el email, la UNIQUE da 409
        userRepository.updateEmail(userId, email, clock.instant());
        events.publishEvent(new EmailChangedEvent(user.getEmail(), email));
        log.info("Email de {} cambiado", userId);
        return email;
    }

    private static String normalize(String raw) {
        String email = raw == null ? "" : raw.strip().toLowerCase(Locale.ROOT);
        int at = email.indexOf('@');
        if (email.length() > EMAIL_MAX || at < 1 || at != email.lastIndexOf('@') || at == email.length() - 1
                || email.chars().anyMatch(Character::isWhitespace)) {
            throw new InvalidUserDataException("email", "Email no válido");
        }
        return email;
    }
}
