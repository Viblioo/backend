package com.revibe.backend.infrastructure.adapters.output.persistence.postgres;

import com.revibe.backend.application.ports.output.user.PublicUser;
import com.revibe.backend.application.ports.output.user.UserQueryPort;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** SQL a mano: la búsqueda filtra bloqueos y ordena por relevancia, cosas que con JPQL quedan peor. */
@Component
@RequiredArgsConstructor
public class UserQueryAdapter implements UserQueryPort {

    private static final String COLUMNS = "u.id, u.username, u.first_name, u.last_name, u.avatar_key, u.bio, "
            + "u.is_private";

    private static final String FIND_ACTIVE = "SELECT " + COLUMNS + " FROM users u WHERE u.id = :id AND u.status = "
            + "'active'";

    // :contains y :prefix llegan con %, _ y \ escapados: lo que escribe el usuario se busca tal cual
    private static final String SEARCH = "SELECT " + COLUMNS + """
             FROM users u
            WHERE u.status = 'active'
              AND u.id <> :viewer
              AND (u.username ILIKE :contains ESCAPE '\\'
                   OR (u.first_name || ' ' || coalesce(u.last_name, '')) ILIKE :contains ESCAPE '\\')
              AND NOT EXISTS (SELECT 1 FROM user_block b
                               WHERE (b.blocker_id = u.id AND b.blocked_id = :viewer)
                                  OR (b.blocker_id = :viewer AND b.blocked_id = u.id))
            ORDER BY lower(u.username::text) = lower(:text) DESC,
                     u.username ILIKE :prefix ESCAPE '\\' DESC,
                     u.username
            LIMIT :limit
            """;

    private static final String FIND_ACTIVE_BY_IDS = "SELECT " + COLUMNS + " FROM users u WHERE u.id IN (:ids) "
            + "AND u.status = 'active'";

    private static final String FIND_ACTIVE_BY_USERNAMES = "SELECT " + COLUMNS + " FROM users u "
            + "WHERE u.username = ANY(CAST(:usernames AS citext[])) AND u.status = 'active'";

    private final JdbcClient jdbc;

    @Override
    public Optional<PublicUser> findActive(UUID userId) {
        return jdbc.sql(FIND_ACTIVE).param("id", userId).query(UserQueryAdapter::map).optional();
    }

    @Override
    public List<PublicUser> search(UUID viewerId, String text, int limit) {
        String escaped = text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        return jdbc.sql(SEARCH)
                .param("viewer", viewerId)
                .param("text", text)
                .param("contains", "%" + escaped + "%")
                .param("prefix", escaped + "%")
                .param("limit", limit)
                .query(UserQueryAdapter::map)
                .list();
    }

    @Override
    public List<PublicUser> findActiveByIds(Collection<UUID> userIds) {
        // Un IN () vacío es SQL no válido: sin ids no hace falta ir a la base de datos
        if (userIds.isEmpty()) {
            return List.of();
        }
        // JdbcClient expande la colección a (?, ?, ...)
        return jdbc.sql(FIND_ACTIVE_BY_IDS).param("ids", userIds).query(UserQueryAdapter::map).list();
    }

    @Override
    public List<PublicUser> findActiveByUsernames(Collection<String> usernames) {
        return jdbc.sql(FIND_ACTIVE_BY_USERNAMES)
                .param("usernames", usernames.toArray(String[]::new))
                .query(UserQueryAdapter::map)
                .list();
    }

    private static PublicUser map(ResultSet rs, int rowNum) throws SQLException {
        return new PublicUser(rs.getObject("id", UUID.class), rs.getString("username"), rs.getString("first_name"),
                rs.getString("last_name"), rs.getString("avatar_key"), rs.getString("bio"),
                rs.getBoolean("is_private"));
    }
}
