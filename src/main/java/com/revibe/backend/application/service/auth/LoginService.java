package com.revibe.backend.application.service.auth;

import static com.revibe.backend.application.service.auth.RateLimits.checkNotBlocked;

import com.revibe.backend.application.ports.input.auth.LoginCommand;
import com.revibe.backend.application.ports.input.auth.LoginOutcome;
import com.revibe.backend.application.ports.input.auth.LoginResult;
import com.revibe.backend.application.ports.input.auth.LoginUseCase;
import com.revibe.backend.application.ports.input.auth.TwoFactorChallenge;
import com.revibe.backend.application.ports.input.auth.TwoFactorLoginCommand;
import com.revibe.backend.application.ports.output.security.LoginChallengePort;
import com.revibe.backend.application.ports.output.security.PasswordHasherPort;
import com.revibe.backend.application.ports.output.security.RateLimit;
import com.revibe.backend.application.ports.output.security.RateLimiterPort;
import com.revibe.backend.application.ports.output.security.SessionDevice;
import com.revibe.backend.application.ports.output.security.SessionPort;
import com.revibe.backend.application.ports.output.security.TwoFactorRepositoryPort;
import com.revibe.backend.application.ports.output.user.UserRepositoryPort;
import com.revibe.backend.domain.exception.AccountNotActiveException;
import com.revibe.backend.domain.exception.InvalidCredentialsException;
import com.revibe.backend.domain.exception.InvalidTwoFactorCodeException;
import com.revibe.backend.domain.model.PasswordPolicy;
import com.revibe.backend.domain.model.TwoFactor;
import com.revibe.backend.domain.model.User;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
public class LoginService implements LoginUseCase {

    private final UserRepositoryPort userRepository;
    private final PasswordHasherPort passwordHasher;
    private final SessionPort sessions;
    private final RateLimiterPort rateLimiter;
    private final TwoFactorRepositoryPort twoFactors;
    private final TwoFactorCodeChecker codeChecker;
    private final LoginChallengePort challenges;

    /**
     * Hash con el que se compara cuando el usuario no existe. Así la respuesta tarda lo mismo (un BCrypt) exista o no,
     * y no se puede averiguar qué usernames están registrados midiendo tiempos.
     */
    private final String dummyHash;

    public LoginService(UserRepositoryPort userRepository, PasswordHasherPort passwordHasher, SessionPort sessions,
            RateLimiterPort rateLimiter, TwoFactorRepositoryPort twoFactors, TwoFactorCodeChecker codeChecker,
            LoginChallengePort challenges) {
        this.userRepository = userRepository;
        this.passwordHasher = passwordHasher;
        this.sessions = sessions;
        this.rateLimiter = rateLimiter;
        this.twoFactors = twoFactors;
        this.codeChecker = codeChecker;
        this.challenges = challenges;
        this.dummyHash = passwordHasher.hash(UUID.randomUUID().toString());
    }

    @Override
    @Transactional(readOnly = true)
    public LoginOutcome login(LoginCommand command) {
        checkNotBlocked(rateLimiter, RateLimit.LOGIN_FAILURES_PER_IP, command.clientIp());

        // Mismo criterio que el registro: se guardan sin espacios y en minúsculas
        var login = command.login().strip().toLowerCase(Locale.ROOT);
        // Un username no puede llevar '@' (ver RegisterRequest), así que no hay ambigüedad
        Optional<User> user = login.contains("@")
                ? userRepository.findByEmail(login)
                : userRepository.findByUsername(login);

        // Por id si existe: entrar con username o con email cuenta para el mismo límite.
        // Si no existe, por lo que se ha escrito: también cuenta, si no el límite delataría qué cuentas existen.
        String accountKey = user.map(u -> u.getId().toString()).orElse(login);

        // Antes de mirar la contraseña: mientras dure el bloqueo ni la correcta entra, si no el límite no sirve
        checkNotBlocked(rateLimiter, RateLimit.LOGIN_FAILURES_PER_ACCOUNT, accountKey);

        if (!passwordMatches(user, command.rawPassword())) {
            rateLimiter.recordFailure(RateLimit.LOGIN_FAILURES_PER_ACCOUNT, accountKey);
            rateLimiter.recordFailure(RateLimit.LOGIN_FAILURES_PER_IP, command.clientIp());
            log.warn("Login fallido: {} desde {}",
                    user.map(u -> "contraseña incorrecta de " + u.getId()).orElse("cuenta inexistente"),
                    command.clientIp());
            throw new InvalidCredentialsException();
        }

        // La contraseña es correcta: se olvidan los fallos de la cuenta aunque no esté activa
        rateLimiter.reset(RateLimit.LOGIN_FAILURES_PER_ACCOUNT, accountKey);

        // El estado se mira DESPUÉS de la contraseña: sin ella no se sabe ni si la cuenta existe
        checkCanLogIn(user.get());

        // La 2FA también: que la pida ya revela que la contraseña es buena
        UUID userId = user.get().getId();
        if (hasTwoFactorEnabled(userId)) {
            log.info("Login de {}: contraseña correcta, se pide la 2FA", userId);
            return new TwoFactorChallenge(challenges.create(userId), challenges.ttl());
        }
        return openSession(user.get(), new SessionDevice(command.deviceName(), command.clientIp()));
    }

    @Override
    @Transactional
    public LoginResult loginWithTwoFactor(TwoFactorLoginCommand command) {
        checkNotBlocked(rateLimiter, RateLimit.LOGIN_FAILURES_PER_IP, command.clientIp());

        Optional<UUID> challengedUser = challenges.find(command.challengeToken());
        if (challengedUser.isEmpty()) {
            rateLimiter.recordFailure(RateLimit.LOGIN_FAILURES_PER_IP, command.clientIp());
            log.warn("Login 2FA fallido: reto caducado o no válido desde {}", command.clientIp());
            throw new InvalidTwoFactorCodeException();
        }
        UUID userId = challengedUser.get();
        String limitKey = userId.toString();
        checkNotBlocked(rateLimiter, RateLimit.TWO_FACTOR_FAILURES_PER_USER, limitKey);

        // Si la 2FA desaparece entre los dos pasos no se puede comprobar el código: hay que volver a empezar
        Optional<TwoFactor> twoFactor = twoFactors.findByUserId(userId).filter(TwoFactor::isEnabled);
        if (twoFactor.isEmpty() || !codeChecker.matchesCodeOrBackup(userId, twoFactor.get().secret(), command.code())) {
            rateLimiter.recordFailure(RateLimit.TWO_FACTOR_FAILURES_PER_USER, limitKey);
            rateLimiter.recordFailure(RateLimit.LOGIN_FAILURES_PER_IP, command.clientIp());
            log.warn("Login 2FA fallido: código incorrecto de {} desde {}", userId, command.clientIp());
            throw new InvalidTwoFactorCodeException();
        }

        rateLimiter.reset(RateLimit.TWO_FACTOR_FAILURES_PER_USER, limitKey);
        challenges.delete(command.challengeToken()); // de un solo uso

        // La cuenta se ha podido suspender o borrar en los minutos entre un paso y otro
        var user = userRepository.findById(userId).orElseThrow(InvalidCredentialsException::new);
        checkCanLogIn(user);
        return openSession(user, new SessionDevice(command.deviceName(), command.clientIp()));
    }

    private LoginResult openSession(User user, SessionDevice device) {
        String token = sessions.create(user.getId(), device);
        log.info("Login de {} desde {}: sesión abierta", user.getId(), device.ip());
        return new LoginResult(user, token, sessions.ttl());
    }

    private boolean hasTwoFactorEnabled(UUID userId) {
        return twoFactors.findByUserId(userId).filter(TwoFactor::isEnabled).isPresent();
    }

    private boolean passwordMatches(Optional<User> user, String rawPassword) {
        if (PasswordPolicy.exceedsMaxBytes(rawPassword)) {
            return false; // no puede coincidir con ninguna contraseña guardada
        }
        if (user.isEmpty()) {
            passwordHasher.matches(rawPassword, dummyHash);
            return false;
        }
        return passwordHasher.matches(rawPassword, user.get().getPasswordHash());
    }

    private static void checkCanLogIn(User user) {
        switch (user.getStatus()) {
            case ACTIVE -> {
                // ok
            }
            case PENDING, SUSPENDED -> {
                log.info("Login rechazado: la cuenta {} está {}", user.getId(), user.getStatus());
                throw new AccountNotActiveException(user.getStatus());
            }
            // Una cuenta borrada se comporta como si no existiera
            case DELETED -> throw new InvalidCredentialsException();
        }
    }
}
