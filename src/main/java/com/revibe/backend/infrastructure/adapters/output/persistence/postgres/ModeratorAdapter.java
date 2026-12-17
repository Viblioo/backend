package com.revibe.backend.infrastructure.adapters.output.persistence.postgres;

import com.revibe.backend.application.ports.output.moderation.ModeratorPort;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ModeratorAdapter implements ModeratorPort {

    private final JdbcClient jdbc;

    @Override
    public boolean isModerator(UUID userId) {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM users WHERE id = :id AND is_moderator AND status = 'active')")
                .param("id", userId)
                .query(Boolean.class)
                .single();
    }
}
