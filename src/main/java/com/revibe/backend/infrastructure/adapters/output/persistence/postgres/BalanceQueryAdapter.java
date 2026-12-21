package com.revibe.backend.infrastructure.adapters.output.persistence.postgres;

import com.revibe.backend.application.ports.output.expense.BalanceQueryPort;
import com.revibe.backend.application.ports.output.expense.BalanceSnapshot;
import com.revibe.backend.domain.model.UserBalance;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Sumas del Tricount por usuario en una sola consulta: lo que pagó, lo que le toca, y las liquidaciones confirmadas que
 * envió y recibió. Gastos borrados y liquidaciones pendientes no cuentan. No mira event_participant: quien se fue sigue
 * apareciendo con sus deudas.
 */
@Component
@RequiredArgsConstructor
public class BalanceQueryAdapter implements BalanceQueryPort {

    private static final String BALANCES = """
            WITH active AS (
                SELECT id, payer_id, amount_cents FROM expense WHERE event_id = :eventId AND deleted_at IS NULL
            ),
            movements AS (
                SELECT payer_id AS user_id, amount_cents AS paid, 0 AS owed, 0 AS sent, 0 AS received FROM active
                UNION ALL
                SELECT es.user_id, 0, es.amount_cents, 0, 0
                  FROM expense_share es JOIN active a ON a.id = es.expense_id
                UNION ALL
                SELECT from_user, 0, 0, amount_cents, 0
                  FROM settlement WHERE event_id = :eventId AND confirmed_at IS NOT NULL
                UNION ALL
                SELECT to_user, 0, 0, 0, amount_cents
                  FROM settlement WHERE event_id = :eventId AND confirmed_at IS NOT NULL
            )
            SELECT user_id, sum(paid) AS paid, sum(owed) AS owed, sum(sent) AS sent, sum(received) AS received
              FROM movements
             GROUP BY user_id
            """;

    private final JdbcClient jdbc;

    @Override
    public BalanceSnapshot load(UUID eventId) {
        List<UserBalance> balances = jdbc.sql(BALANCES)
                .param("eventId", eventId)
                .query((rs, rowNum) -> new UserBalance(rs.getObject("user_id", UUID.class), rs.getLong("paid"),
                        rs.getLong("owed"), rs.getLong("sent"), rs.getLong("received")))
                .list();

        return jdbc.sql("""
                SELECT coalesce(sum(amount_cents), 0) AS total, count(*) AS n
                  FROM expense
                 WHERE event_id = :eventId AND deleted_at IS NULL
                """)
                .param("eventId", eventId)
                .query((rs, rowNum) -> new BalanceSnapshot(rs.getLong("total"), rs.getInt("n"), balances))
                .single();
    }
}
