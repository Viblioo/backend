package com.revibe.backend.infrastructure.adapters.output.persistence.postgres;

import com.revibe.backend.application.ports.output.user.UserSettingsRepositoryPort;
import com.revibe.backend.domain.model.UserSettings;
import com.revibe.backend.infrastructure.adapters.output.persistence.postgres.entity.UserSettingsEntity;
import com.revibe.backend.infrastructure.adapters.output.persistence.postgres.repository.UserSettingsJpaRepository;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

@Component
@RequiredArgsConstructor
public class UserSettingsPersistenceAdapter implements UserSettingsRepositoryPort {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final TypeReference<Map<String, Boolean>> PREFS_TYPE = new TypeReference<>() {
    };

    private final UserSettingsJpaRepository jpaRepository;

    @Override
    public Optional<UserSettings> findByUserId(UUID userId) {
        return jpaRepository.findById(userId)
                .map(e -> new UserSettings(e.getUserId(), e.getLanguage(),
                        JSON.readValue(e.getNotifPrefs(), PREFS_TYPE)));
    }

    @Override
    public void save(UserSettings settings) {
        var entity = new UserSettingsEntity();
        entity.setUserId(settings.userId());
        entity.setLanguage(settings.language());
        entity.setNotifPrefs(JSON.writeValueAsString(settings.notificationPrefs()));
        jpaRepository.save(entity); // id asignado: merge, que inserta o actualiza
    }
}
