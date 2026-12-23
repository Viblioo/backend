package com.revibe.backend.infrastructure.adapters.output.persistence.postgres;

import com.revibe.backend.application.ports.output.account.AccountDeletionPort;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * El borrado de cuenta con SQL a mano: son muchas tablas y todo tiene que ir en la misma transacción.
 * <p>
 * Qué se queda: la fila de users anonimizada, sus gastos y liquidaciones del Tricount (son también de los demás), sus
 * mensajes del chat, que salen como "Usuario eliminado", y las denuncias (las que hizo y las que recibió), que son
 * historial de moderación y no llevan datos personales suyos.
 */
@Component
@RequiredArgsConstructor
public class AccountDeletionAdapter implements AccountDeletionPort {

    private final JdbcClient jdbc;

    @Override
    public List<String> anonymize(UUID userId, Instant now) {
        var at = OffsetDateTime.ofInstant(now, ZoneOffset.UTC);
        List<String> files = new ArrayList<>();

        String avatar = jdbc.sql("SELECT avatar_key FROM users WHERE id = :u FOR UPDATE")
                .param("u", userId)
                .query(String.class)
                .optional()
                .orElse(null);
        if (avatar != null) {
            files.add(avatar);
        }

        // Sus fotos y vídeos del álbum: fuera de las galerías y del almacén (son datos suyos), con las portadas
        jdbc.sql("""
                UPDATE photo SET status = 'deleted'
                 WHERE uploader_id = :u AND status <> 'deleted'
                RETURNING storage_key, poster_key
                """).param("u", userId).query((rs, rowNum) -> {
            files.add(rs.getString("storage_key"));
            String poster = rs.getString("poster_key");
            if (poster != null) {
                files.add(poster);
            }
            return null;
        }).list();

        // Sus publicaciones (con sus likes y comentarios, en cascada), y sus likes y comentarios en las de otros
        jdbc.sql("DELETE FROM post WHERE author_id = :u").param("u", userId).update();
        jdbc.sql("DELETE FROM post_like WHERE user_id = :u").param("u", userId).update();
        jdbc.sql("DELETE FROM post_comment_like WHERE user_id = :u").param("u", userId).update();
        jdbc.sql("DELETE FROM post_comment WHERE author_id = :u").param("u", userId).update();

        // Relaciones sociales en los dos sentidos
        jdbc.sql("DELETE FROM follow WHERE follower_id = :u OR followed_id = :u").param("u", userId).update();
        jdbc.sql("DELETE FROM follow_request WHERE sender_id = :u OR receiver_id = :u").param("u", userId).update();
        jdbc.sql("DELETE FROM friendship WHERE user_a = :u OR user_b = :u").param("u", userId).update();
        jdbc.sql("DELETE FROM user_block WHERE blocker_id = :u OR blocked_id = :u").param("u", userId).update();

        jdbc.sql("DELETE FROM user_2fa WHERE user_id = :u").param("u", userId).update();
        jdbc.sql("DELETE FROM user_2fa_backup_code WHERE user_id = :u").param("u", userId).update();
        jdbc.sql("DELETE FROM user_devices WHERE user_id = :u").param("u", userId).update();
        jdbc.sql("DELETE FROM user_settings WHERE user_id = :u").param("u", userId).update();
        jdbc.sql("DELETE FROM event_interest WHERE user_id = :u").param("u", userId).update();
        // Sus "No me interesa" y los que otros le han puesto
        jdbc.sql("""
                DELETE FROM discovery_dismissal
                 WHERE user_id = :u OR (target_type = 'user' AND target_id = :u)
                """).param("u", userId).update();
        // Las suyas y las que generó en otros ("X te ha seguido"): no deben seguir enseñando a alguien que ya no está
        jdbc.sql("DELETE FROM notification WHERE to_user_id = :u OR from_user_id = :u").param("u", userId).update();

        // Planes que no han empezado: los suyos se cancelan y de los demás sale
        jdbc.sql("""
                UPDATE event SET status = 'cancelled'
                 WHERE owner_id = :u AND status = 'active' AND starts_at > :now
                """).param("u", userId).param("now", at).update();
        jdbc.sql("""
                UPDATE event_participant p SET status = 'left'
                  FROM event e
                 WHERE p.event_id = e.id AND p.user_id = :u AND p.role <> 'owner'
                   AND p.status IN ('accepted', 'invited', 'requested') AND e.starts_at > :now
                """).param("u", userId).param("now", at).update();

        // La fila se queda sin datos personales. username y email cambian a valores que nadie puede registrar
        // (el email acaba en .invalid) para que el original quede libre.
        String hex = userId.toString().replace("-", "");
        jdbc.sql("""
                UPDATE users
                   SET status = 'deleted', deleted_at = :now,
                       username = :username, email = :email, email_verified_at = NULL,
                       password_hash = '!', first_name = 'Usuario eliminado', last_name = NULL,
                       birth_date = DATE '1900-01-01', bio = NULL, avatar_key = NULL, is_private = true,
                       username_changed_at = NULL, is_moderator = false
                 WHERE id = :u
                """)
                .param("u", userId)
                .param("now", at)
                .param("username", "deleted_" + hex.substring(0, 22))
                .param("email", "deleted+" + hex + "@deleted.invalid")
                .update();

        return files;
    }
}
