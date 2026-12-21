package com.revibe.backend.infrastructure.adapters.output.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class TotpAdapterTest {

    /** El secreto de los vectores de prueba de la RFC 6238 (SHA1): "12345678901234567890" en ASCII. */
    private static final String RFC_SECRET = TotpAdapter.Base32
            .encode("12345678901234567890".getBytes(StandardCharsets.US_ASCII));

    private static TotpAdapter at(long epochSecond) {
        return new TotpAdapter(Clock.fixed(Instant.ofEpochSecond(epochSecond), ZoneOffset.UTC));
    }

    @Test
    void base32MatchesTheRfcEncoding() {
        assertThat(RFC_SECRET).isEqualTo("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ");
        assertThat(TotpAdapter.Base32.decode(RFC_SECRET))
                .isEqualTo("12345678901234567890".getBytes(StandardCharsets.US_ASCII));
    }

    /** RFC 6238, apéndice B: son de 8 cifras; las apps muestran las 6 últimas. */
    @ParameterizedTest
    @CsvSource({"59, 287082", "1111111109, 081804", "1234567890, 005924", "20000000000, 353130"})
    void generatesTheRfcTestVectors(long epochSecond, String expected) {
        assertThat(at(epochSecond).codeAt(RFC_SECRET, Instant.ofEpochSecond(epochSecond))).isEqualTo(expected);
        assertThat(at(epochSecond).verify(RFC_SECRET, expected)).hasValue(epochSecond / 30);
    }

    @Test
    void acceptsTheNeighbourIntervalsButNotFurther() {
        long now = 1_234_567_890;
        var totp = at(now);

        assertThat(totp.verify(RFC_SECRET, totp.codeAt(RFC_SECRET, Instant.ofEpochSecond(now - 30)))).isPresent();
        assertThat(totp.verify(RFC_SECRET, totp.codeAt(RFC_SECRET, Instant.ofEpochSecond(now + 30)))).isPresent();
        assertThat(totp.verify(RFC_SECRET, totp.codeAt(RFC_SECRET, Instant.ofEpochSecond(now - 90)))).isEmpty();
        assertThat(totp.verify(RFC_SECRET, totp.codeAt(RFC_SECRET, Instant.ofEpochSecond(now + 90)))).isEmpty();
    }

    @Test
    void rejectsMalformedCodes() {
        var totp = at(59);
        assertThat(totp.verify(RFC_SECRET, null)).isEmpty();
        assertThat(totp.verify(RFC_SECRET, "28708")).isEmpty();
        assertThat(totp.verify(RFC_SECRET, "2870822")).isEmpty();
        assertThat(totp.verify(RFC_SECRET, "28708a")).isEmpty();
    }

    @Test
    void generatedSecretsAre160BitsAndDifferent() {
        var totp = at(0);
        String a = totp.generateSecret();
        String b = totp.generateSecret();

        assertThat(TotpAdapter.Base32.decode(a)).hasSize(20);
        assertThat(a).isNotEqualTo(b).matches("[A-Z2-7]{32}");
    }

    @Test
    void otpauthUriHasWhatTheAppsExpect() {
        String uri = at(0).otpauthUri("JBSWY3DPEHPK3PXP", "maria@example.com");

        assertThat(uri).isEqualTo("otpauth://totp/Revibe%3Amaria%40example.com"
                + "?secret=JBSWY3DPEHPK3PXP&issuer=Revibe&algorithm=SHA1&digits=6&period=30");
    }
}
