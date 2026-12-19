package com.revibe.backend.application.service.auth;

import com.revibe.backend.application.ports.output.security.BackupCodeRepositoryPort;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Códigos de respaldo de la 2FA, para entrar si se pierde el móvil con la app de autenticación. Son 10, de 10
 * caracteres (unos 49 bits cada uno), se enseñan una sola vez y se guardan con SHA-256: con esa entropía no hace falta
 * un hash lento como BCrypt.
 */
@Component
@RequiredArgsConstructor
public class BackupCodes {

    public static final int COUNT = 10;
    private static final int LENGTH = 10;
    /** Sin 0/o, 1/l/i: que no se confundan al copiarlos a mano. */
    private static final String ALPHABET = "abcdefghjkmnpqrstuvwxyz23456789";
    private static final Pattern FORMAT = Pattern.compile("^[" + ALPHABET + "]{" + LENGTH + "}$");
    private static final SecureRandom RANDOM = new SecureRandom();

    private final BackupCodeRepositoryPort repository;
    private final Clock clock;

    /** Genera códigos nuevos (los anteriores dejan de valer) y los devuelve en claro, con formato xxxxx-xxxxx. */
    public List<String> regenerate(UUID userId) {
        List<String> codes = new ArrayList<>();
        List<String> hashes = new ArrayList<>();
        for (int i = 0; i < COUNT; i++) {
            StringBuilder raw = new StringBuilder();
            for (int j = 0; j < LENGTH; j++) {
                raw.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
            }
            codes.add(raw.substring(0, LENGTH / 2) + "-" + raw.substring(LENGTH / 2));
            hashes.add(sha256Hex(raw.toString()));
        }
        repository.replace(userId, hashes, clock.instant());
        return codes;
    }

    /** true si {@code input} parece un código de respaldo (y no un TOTP de 6 cifras). */
    public static boolean looksLikeBackupCode(String input) {
        return input != null && FORMAT.matcher(normalize(input)).matches();
    }

    /** Gasta el código si es uno de los del usuario sin usar. */
    public boolean consume(UUID userId, String input) {
        if (!looksLikeBackupCode(input)) {
            return false;
        }
        return repository.consume(userId, sha256Hex(normalize(input)), clock.instant());
    }

    public int remaining(UUID userId) {
        return repository.countUnused(userId);
    }

    public void deleteAll(UUID userId) {
        repository.deleteAll(userId);
    }

    private static String normalize(String input) {
        return input.strip().toLowerCase(Locale.ROOT).replace("-", "").replace(" ", "");
    }

    private static String sha256Hex(String s) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(d);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
