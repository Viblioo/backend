package com.revibe.backend.infrastructure.adapters.output.security;

import com.revibe.backend.application.ports.output.security.TotpPort;
import java.net.URLEncoder;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.OptionalLong;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * TOTP según RFC 6238 con los parámetros que entienden todas las apps: HMAC-SHA1, 6 cifras, intervalos de 30 s. Sin
 * librería: es poco código y así no depende de nadie.
 */
@Component
@RequiredArgsConstructor
public class TotpAdapter implements TotpPort {

    static final String ISSUER = "Revibe";
    private static final int SECRET_BYTES = 20; // 160 bits, lo que recomienda la RFC 4226 para SHA1
    private static final long PERIOD_SECONDS = 30;
    private static final int DIGITS = 6;
    private static final int MODULO = 1_000_000;
    /** Intervalos de margen a cada lado: el reloj del móvil puede ir algo adelantado o atrasado. */
    private static final int ALLOWED_DRIFT = 1;

    private static final SecureRandom RANDOM = new SecureRandom();

    private final Clock clock;

    @Override
    public String generateSecret() {
        var bytes = new byte[SECRET_BYTES];
        RANDOM.nextBytes(bytes);
        return Base32.encode(bytes);
    }

    @Override
    public String otpauthUri(String secret, String accountName) {
        String label = encode(ISSUER + ":" + accountName);
        return "otpauth://totp/%s?secret=%s&issuer=%s&algorithm=SHA1&digits=%d&period=%d"
                .formatted(label, secret, encode(ISSUER), DIGITS, PERIOD_SECONDS);
    }

    @Override
    public OptionalLong verify(String secret, String code) {
        if (code == null || code.length() != DIGITS || !code.chars().allMatch(Character::isDigit)) {
            return OptionalLong.empty();
        }
        byte[] key = Base32.decode(secret);
        long current = timeStep(clock.instant());
        byte[] given = code.getBytes(StandardCharsets.US_ASCII);
        for (long step = current - ALLOWED_DRIFT; step <= current + ALLOWED_DRIFT; step++) {
            // Comparación en tiempo constante: que no se pueda adivinar el código cifra a cifra midiendo tiempos
            if (MessageDigest.isEqual(given, codeFor(key, step).getBytes(StandardCharsets.US_ASCII))) {
                return OptionalLong.of(step);
            }
        }
        return OptionalLong.empty();
    }

    /** El código que mostraría la app en ese instante. Público para los tests. */
    public String codeAt(String secret, Instant instant) {
        return codeFor(Base32.decode(secret), timeStep(instant));
    }

    private static long timeStep(Instant instant) {
        return Math.floorDiv(instant.getEpochSecond(), PERIOD_SECONDS);
    }

    /** HOTP (RFC 4226) con el intervalo como contador. */
    static String codeFor(byte[] key, long counter) {
        try {
            Mac mac = Mac.getInstance("HmacSHA1");
            mac.init(new SecretKeySpec(key, "HmacSHA1"));
            byte[] hash = mac.doFinal(ByteBuffer.allocate(Long.BYTES).putLong(counter).array());
            int offset = hash[hash.length - 1] & 0x0f;
            int binary = ((hash[offset] & 0x7f) << 24)
                    | ((hash[offset + 1] & 0xff) << 16)
                    | ((hash[offset + 2] & 0xff) << 8)
                    | (hash[offset + 3] & 0xff);
            return "%06d".formatted(binary % MODULO);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String encode(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8).replace("+", "%20");
    }

    /** Base32 de la RFC 4648 sin relleno, que es lo que esperan las apps en el parámetro secret. */
    static final class Base32 {

        private static final String ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";

        private Base32() {
        }

        static String encode(byte[] data) {
            var out = new StringBuilder((data.length * 8 + 4) / 5);
            int buffer = 0;
            int bits = 0;
            for (byte b : data) {
                buffer = (buffer << 8) | (b & 0xff);
                bits += 8;
                while (bits >= 5) {
                    out.append(ALPHABET.charAt((buffer >> (bits - 5)) & 0x1f));
                    bits -= 5;
                }
            }
            if (bits > 0) {
                out.append(ALPHABET.charAt((buffer << (5 - bits)) & 0x1f));
            }
            return out.toString();
        }

        static byte[] decode(String text) {
            String clean = text.replace("=", "").replace(" ", "").toUpperCase(java.util.Locale.ROOT);
            var out = new byte[clean.length() * 5 / 8];
            int buffer = 0;
            int bits = 0;
            int index = 0;
            for (char c : clean.toCharArray()) {
                int value = ALPHABET.indexOf(c);
                if (value < 0) {
                    throw new IllegalArgumentException("Carácter no válido en Base32: " + c);
                }
                buffer = (buffer << 5) | value;
                bits += 5;
                if (bits >= 8) {
                    out[index++] = (byte) (buffer >> (bits - 8));
                    bits -= 8;
                }
            }
            return out;
        }
    }
}
