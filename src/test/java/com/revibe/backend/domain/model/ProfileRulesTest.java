package com.revibe.backend.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.revibe.backend.domain.exception.InvalidUserDataException;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class ProfileRulesTest {

    private static final Instant NOW = Instant.parse("2026-12-16T12:00:00Z");

    @Test
    void usernameIsLowercasedAndStripped() {
        assertThat(ProfileRules.username("  Maria.Lopez_ ")).isEqualTo("maria.lopez_");
    }

    @Test
    void usernameRejectsBadFormat() {
        assertThatThrownBy(() -> ProfileRules.username("ab")).isInstanceOf(InvalidUserDataException.class);
        assertThatThrownBy(() -> ProfileRules.username("maría")).isInstanceOf(InvalidUserDataException.class);
        assertThatThrownBy(() -> ProfileRules.username("a".repeat(31))).isInstanceOf(InvalidUserDataException.class);
        assertThatThrownBy(() -> ProfileRules.username("con espacio")).isInstanceOf(InvalidUserDataException.class);
    }

    @Test
    void blankBioAndLastNameAreRemoved() {
        assertThat(ProfileRules.bio("   ")).isNull();
        assertThat(ProfileRules.lastName("")).isNull();
    }

    @Test
    void bioCountsCharactersNotJavaChars() {
        // 160 emojis = 320 chars de Java, pero 160 caracteres para PostgreSQL
        assertThat(ProfileRules.bio("😀".repeat(160))).hasSize(320);
        assertThatThrownBy(() -> ProfileRules.bio("😀".repeat(161))).isInstanceOf(InvalidUserDataException.class);
    }

    @Test
    void firstNameCannotBeEmpty() {
        assertThatThrownBy(() -> ProfileRules.firstName("  ")).isInstanceOf(InvalidUserDataException.class)
                .extracting("field")
                .isEqualTo("firstName");
    }

    @Test
    void usernameCooldownIsFourteenDays() {
        assertThat(ProfileRules.nextUsernameChange(null, NOW)).isNull();
        Instant thirteenDaysAgo = NOW.minus(ProfileRules.USERNAME_CHANGE_COOLDOWN).plusSeconds(86_400);
        assertThat(ProfileRules.nextUsernameChange(thirteenDaysAgo, NOW)).isEqualTo(NOW.plusSeconds(86_400));
        assertThat(ProfileRules.nextUsernameChange(NOW.minus(ProfileRules.USERNAME_CHANGE_COOLDOWN), NOW)).isNull();
    }
}
