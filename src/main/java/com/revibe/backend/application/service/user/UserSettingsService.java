package com.revibe.backend.application.service.user;

import com.revibe.backend.application.ports.input.user.UpdateSettingsCommand;
import com.revibe.backend.application.ports.input.user.UserSettingsUseCase;
import com.revibe.backend.application.ports.input.user.UserSettingsView;
import com.revibe.backend.application.ports.output.security.TwoFactorRepositoryPort;
import com.revibe.backend.application.ports.output.user.UserSettingsRepositoryPort;
import com.revibe.backend.domain.exception.InvalidUserDataException;
import com.revibe.backend.domain.model.TwoFactor;
import com.revibe.backend.domain.model.UserSettings;
import java.util.HashMap;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserSettingsService implements UserSettingsUseCase {

    /** Las preferencias se van fusionando entre peticiones: sin tope el JSON podría crecer sin fin. */
    public static final int MAX_NOTIFICATION_PREFS = 50;

    private final UserSettingsRepositoryPort settingsRepository;
    private final TwoFactorRepositoryPort twoFactors;

    @Override
    @Transactional(readOnly = true)
    public UserSettingsView get(UUID userId) {
        return view(load(userId));
    }

    @Override
    @Transactional
    public UserSettingsView update(UpdateSettingsCommand command) {
        var current = load(command.userId());

        String language = command.language() != null ? command.language() : current.language();
        var prefs = new HashMap<>(current.notificationPrefs());
        if (command.notificationPrefs() != null) {
            prefs.putAll(command.notificationPrefs());
        }
        if (prefs.size() > MAX_NOTIFICATION_PREFS) {
            throw new InvalidUserDataException("notificationPrefs",
                    "Como mucho %d tipos de notificación".formatted(MAX_NOTIFICATION_PREFS));
        }

        var updated = new UserSettings(command.userId(), language, prefs);
        settingsRepository.save(updated);
        log.info("Ajustes de {} actualizados", command.userId());
        return view(updated);
    }

    private UserSettings load(UUID userId) {
        return settingsRepository.findByUserId(userId).orElseGet(() -> UserSettings.defaults(userId));
    }

    private UserSettingsView view(UserSettings settings) {
        boolean twoFactorEnabled = twoFactors.findByUserId(settings.userId()).filter(TwoFactor::isEnabled).isPresent();
        return new UserSettingsView(settings, twoFactorEnabled);
    }
}
