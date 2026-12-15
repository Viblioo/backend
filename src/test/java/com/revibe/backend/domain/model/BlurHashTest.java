package com.revibe.backend.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class BlurHashTest {

    @Test
    void acceptsRealHashes() {
        // Ejemplos de blurha.sh
        assertThat(BlurHash.isValid("LEHV6nWB2yk8pyo0adR*.7kCMdnj")).isTrue();
        assertThat(BlurHash.isValid("LGF5]+Yk^6#M@-5c,1J5@[or[Q6.")).isTrue();
        assertThat(BlurHash.isValid("L6PZfSi_.AyE_3t7t7R**0o#DgR4")).isTrue();
    }

    @Test
    void rejectsWrongLengthOrCharacters() {
        assertThat(BlurHash.isValid(null)).isFalse();
        assertThat(BlurHash.isValid("")).isFalse();
        assertThat(BlurHash.isValid("LEHV6nWB2yk8pyo0adR*.7kCMdn")).isFalse(); // le falta uno
        assertThat(BlurHash.isValid("LEHV6nWB2yk8pyo0adR*.7kCMdnjX")).isFalse(); // le sobra uno
        assertThat(BlurHash.isValid("LEHV6nWB2yk8pyo0adR*.7kCMdn<")).isFalse(); // < no es base83
        assertThat(BlurHash.isValid("x".repeat(BlurHash.MAX_LENGTH + 1))).isFalse();
    }
}
