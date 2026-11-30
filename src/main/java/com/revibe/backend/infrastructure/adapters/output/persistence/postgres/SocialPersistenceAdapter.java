package com.revibe.backend.infrastructure.adapters.output.persistence.postgres;

import com.revibe.backend.application.ports.output.social.SocialGraphPort;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Amistades y bloqueos leídos directamente de PostgreSQL. Con JdbcClient y SQL a mano porque friendship y user_block
 * todavía no tienen entidades JPA; cuando se haga el módulo social se puede pasar a repositorios.
 */
@Component
@RequiredArgsConstructor
public class SocialPersistenceAdapter implements SocialGraphPort {

    /** friendship guarda cada par una sola vez con CHECK (user_a < user_b): se ordena igual al buscar. */
    private static final String ARE_FRIENDS = """
            SELECT EXISTS (
              SELECT 1 FROM friendship
               WHERE user_a = LEAST(:a, :b) AND user_b = GREATEST(:a, :b))
            """;

    private static final String IS_BLOCKED_EITHER_WAY = """
            SELECT EXISTS (
              SELECT 1 FROM user_block
               WHERE (blocker_id = :a AND blocked_id = :b)
                  OR (blocker_id = :b AND blocked_id = :a))
            """;

    private final JdbcClient jdbc;

    @Override
    public boolean areFriends(UUID a, UUID b) {
        return exists(ARE_FRIENDS, a, b);
    }

    @Override
    public boolean isBlockedEitherWay(UUID a, UUID b) {
        return exists(IS_BLOCKED_EITHER_WAY, a, b);
    }

    private boolean exists(String sql, UUID a, UUID b) {
        return Boolean.TRUE.equals(jdbc.sql(sql).param("a", a).param("b", b).query(Boolean.class).single());
    }
}
