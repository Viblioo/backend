package com.revibe.backend.infrastructure.adapters.output.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import org.junit.jupiter.api.Test;

class TwoFactorSecretCipherTest {

    private static final String KEY = Base64.getEncoder().encodeToString(new byte[32]);
    private static final String OTHER_KEY = Base64.getEncoder().encodeToString("x".repeat(32).getBytes());

    private final TwoFactorSecretCipher cipher = new TwoFactorSecretCipher(KEY);

    @Test
    void roundTripsAndNeverStoresThePlaintext() {
        byte[] stored = cipher.encrypt("JBSWY3DPEHPK3PXP");

        assertThat(new String(stored, StandardCharsets.ISO_8859_1)).doesNotContain("JBSWY3DPEHPK3PXP");
        assertThat(cipher.decrypt(stored)).isEqualTo("JBSWY3DPEHPK3PXP");
    }

    @Test
    void sameSecretGivesDifferentBytesEachTime() {
        assertThat(cipher.encrypt("JBSWY3DPEHPK3PXP")).isNotEqualTo(cipher.encrypt("JBSWY3DPEHPK3PXP"));
    }

    @Test
    void tamperedDataOrWrongKeyFails() {
        byte[] stored = cipher.encrypt("JBSWY3DPEHPK3PXP");
        byte[] tampered = stored.clone();
        tampered[tampered.length - 1] ^= 1;

        assertThatThrownBy(() -> cipher.decrypt(tampered)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new TwoFactorSecretCipher(OTHER_KEY).decrypt(stored))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void rejectsKeysThatAreNot32Bytes() {
        assertThatThrownBy(() -> new TwoFactorSecretCipher(Base64.getEncoder().encodeToString(new byte[16])))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("32 bytes");
        assertThatThrownBy(() -> new TwoFactorSecretCipher("esto no es base64!"))
                .isInstanceOf(IllegalStateException.class);
    }
}
