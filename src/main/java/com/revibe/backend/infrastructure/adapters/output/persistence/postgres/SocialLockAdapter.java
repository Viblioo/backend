package com.revibe.backend.infrastructure.adapters.output.persistence.postgres;

import com.revibe.backend.application.ports.output.social.SocialLockPort;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Advisory locks de PostgreSQL a nivel de transacción: se sueltan solos en el commit o rollback. JdbcClient usa la
 * misma conexión que la transacción JPA en curso.
 * <p>
 * La clave es un hash de los dos ids ordenados, calculado en SQL en los dos métodos para que la misma pareja dé siempre
 * la misma clave. Un choque de hash entre parejas distintas solo hace esperar de más, no rompe nada.
 */
@Component
@RequiredArgsConstructor
public class SocialLockAdapter implements SocialLockPort {

    private static final String PAIR_KEY = "hashtextextended(LEAST(%1$s::text, %2$s::text) || GREATEST(%1$s::text, "
            + "%2$s::text), 0)";

    // count(*) en vez de devolver el void de pg_advisory_xact_lock
    private static final String LOCK_PAIR = "SELECT count(*) FROM (SELECT pg_advisory_xact_lock("
            + PAIR_KEY.formatted("CAST(:a AS uuid)", "CAST(:b AS uuid)") + ")) l";

    private static final String LOCK_PAIR_OF_REQUEST = "SELECT count(*) FROM (SELECT pg_advisory_xact_lock("
            + PAIR_KEY.formatted("sender_id", "receiver_id") + ") FROM follow_request WHERE id = :id) l";

    private final JdbcClient jdbc;

    @Override
    public void lockPair(UUID a, UUID b) {
        jdbc.sql(LOCK_PAIR).param("a", a).param("b", b).query(Long.class).single();
    }

    @Override
    public void lockPairOfRequest(UUID requestId) {
        jdbc.sql(LOCK_PAIR_OF_REQUEST).param("id", requestId).query(Long.class).single();
    }
}
