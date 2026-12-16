package com.revibe.backend.domain.model;

import com.revibe.backend.domain.exception.InvalidUserDataException;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/** Reglas de los datos del perfil que el usuario puede cambiar. Los límites son los de la tabla users (V1). */
public final class ProfileRules {

    /** El mismo formato que el CHECK de users.username. */
    private static final Pattern USERNAME = Pattern.compile("^[a-z0-9_.]{3,30}$");

    public static final int FIRST_NAME_MAX = 50;
    public static final int LAST_NAME_MAX = 80;
    public static final int BIO_MAX = 160;

    /** Como Instagram: el username no se puede cambiar cada dos por tres (lo usan otros para encontrarte). */
    public static final Duration USERNAME_CHANGE_COOLDOWN = Duration.ofDays(14);

    private ProfileRules() {
    }

    /** Username en minúsculas y sin espacios a los lados; lanza InvalidUserDataException si no vale. */
    public static String username(String raw) {
        String value = raw == null ? "" : raw.strip().toLowerCase(Locale.ROOT);
        if (!USERNAME.matcher(value).matches()) {
            throw new InvalidUserDataException("username", "Entre 3 y 30 caracteres: letras, números, '_' o '.'");
        }
        return value;
    }

    public static String firstName(String raw) {
        String value = raw == null ? "" : raw.strip();
        // VARCHAR cuenta caracteres (code points), no chars de Java: un emoji son dos chars
        if (value.isEmpty()) {
            throw new InvalidUserDataException("firstName", "El nombre no puede estar vacío");
        }
        if (value.codePointCount(0, value.length()) > FIRST_NAME_MAX) {
            throw new InvalidUserDataException("firstName", "Máximo " + FIRST_NAME_MAX + " caracteres");
        }
        return value;
    }

    /** Vacío = quitarlo (null). */
    public static @Nullable String lastName(String raw) {
        String value = blankToNull(raw);
        if (value != null && value.codePointCount(0, value.length()) > LAST_NAME_MAX) {
            throw new InvalidUserDataException("lastName", "Máximo " + LAST_NAME_MAX + " caracteres");
        }
        return value;
    }

    /** Vacía = quitarla (null). Se respetan los saltos de línea de dentro. */
    public static @Nullable String bio(String raw) {
        String value = blankToNull(raw);
        if (value != null && value.codePointCount(0, value.length()) > BIO_MAX) {
            throw new InvalidUserDataException("bio", "Máximo " + BIO_MAX + " caracteres");
        }
        return value;
    }

    /** Cuándo podrá volver a cambiar el username; null si ya puede. */
    public static @Nullable Instant nextUsernameChange(@Nullable
    Instant lastChange, Instant now) {
        if (lastChange == null) {
            return null;
        }
        Instant next = lastChange.plus(USERNAME_CHANGE_COOLDOWN);
        return next.isAfter(now) ? next : null;
    }

    private static @Nullable String blankToNull(String raw) {
        return raw == null || raw.isBlank() ? null : raw.strip();
    }
}
