package com.revibe.backend.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.revibe.backend.application.ports.input.user.UpdateSettingsCommand;
import com.revibe.backend.application.ports.output.security.TwoFactorRepositoryPort;
import com.revibe.backend.application.ports.output.user.UserSettingsRepositoryPort;
import com.revibe.backend.application.service.user.UserSettingsService;
import com.revibe.backend.domain.exception.InvalidUserDataException;
import com.revibe.backend.domain.model.TwoFactor;
import com.revibe.backend.domain.model.UserSettings;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class UserSettingsServiceTest {

    private final UUID userId = UUID.randomUUID();

    @Mock
    private UserSettingsRepositoryPort settingsRepository;
    @Mock
    private TwoFactorRepositoryPort twoFactors;

    private UserSettingsService service;

    @BeforeEach
    void setUp() {
        service = new UserSettingsService(settingsRepository, twoFactors);
    }

    @Test
    void userWithoutRowGetsTheDefaults() {
        var view = service.get(userId);

        assertThat(view.settings()).isEqualTo(UserSettings.defaults(userId));
        assertThat(view.twoFactorEnabled()).isFalse();
    }

    @Test
    void reportsTwoFactorOnlyWhenConfirmed() {
        when(twoFactors.findByUserId(userId)).thenReturn(Optional.of(new TwoFactor(userId, "S", null)));
        assertThat(service.get(userId).twoFactorEnabled()).isFalse();

        when(twoFactors.findByUserId(userId)).thenReturn(Optional.of(new TwoFactor(userId, "S", Instant.now())));
        assertThat(service.get(userId).twoFactorEnabled()).isTrue();
    }

    @Test
    void updateChangesOnlyWhatComesAndMergesPrefs() {
        when(settingsRepository.findByUserId(userId))
                .thenReturn(Optional.of(new UserSettings(userId, "es", Map.of("chat", true, "expenses", true))));

        var view = service.update(new UpdateSettingsCommand(userId, null, Map.of("expenses", false)));

        var expected = new UserSettings(userId, "es", Map.of("chat", true, "expenses", false));
        assertThat(view.settings()).isEqualTo(expected);
        verify(settingsRepository).save(expected);
    }

    @Test
    void updateLanguageKeepsPrefs() {
        when(settingsRepository.findByUserId(userId))
                .thenReturn(Optional.of(new UserSettings(userId, "es", Map.of("chat", false))));

        var view = service.update(new UpdateSettingsCommand(userId, "en", null));

        assertThat(view.settings()).isEqualTo(new UserSettings(userId, "en", Map.of("chat", false)));
    }

    @Test
    void tooManyPrefsInTotalIsRejected() {
        var many = new HashMap<String, Boolean>();
        for (int i = 0; i < UserSettingsService.MAX_NOTIFICATION_PREFS; i++) {
            many.put("tipo" + i, true);
        }
        when(settingsRepository.findByUserId(userId)).thenReturn(Optional.of(new UserSettings(userId, "es", many)));

        assertThatThrownBy(() -> service.update(new UpdateSettingsCommand(userId, null, Map.of("otro", true))))
                .isInstanceOf(InvalidUserDataException.class);
        verify(settingsRepository, never()).save(any());
    }
}
