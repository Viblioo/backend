package com.revibe.backend.domain.model;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Getter;
import org.jspecify.annotations.Nullable;

/**
 * Usuario del dominio. No sabe nada de JPA, Spring ni HTTP.
 */
@Getter
@AllArgsConstructor
public class User {

    private final UUID id;
    private final String username;
    private final String email;
    private final String passwordHash;
    private final String firstName;
    private final String lastName;
    private final LocalDate birthDate;
    private final UserStatus status;
    private final Instant createdAt;
    private final @Nullable String bio;
    private final @Nullable String avatarKey;
    private final boolean isPrivate;
    /** Último cambio de username; null si nunca lo ha cambiado. */
    private final @Nullable Instant usernameChangedAt;

    /** Usuario recién registrado (o sin datos de perfil): sin bio, sin avatar y con la cuenta pública. */
    public User(UUID id, String username, String email, String passwordHash, String firstName, String lastName,
            LocalDate birthDate, UserStatus status, Instant createdAt) {
        this(id, username, email, passwordHash, firstName, lastName, birthDate, status, createdAt, null, null, false,
                null);
    }
}
