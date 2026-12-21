package com.revibe.backend.infrastructure.adapters.output.persistence.postgres;

import static com.revibe.backend.infrastructure.adapters.output.persistence.postgres.ExpensePersistenceAdapter.instant;
import static com.revibe.backend.infrastructure.adapters.output.persistence.postgres.ExpensePersistenceAdapter.timestamp;

import com.revibe.backend.application.ports.output.expense.SettlementRepositoryPort;
import com.revibe.backend.domain.exception.ClientRequestIdConflictException;
import com.revibe.backend.domain.model.Settlement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** settlement con SQL a mano, igual que ExpensePersistenceAdapter. */
@Component
@RequiredArgsConstructor
public class SettlementPersistenceAdapter implements SettlementRepositoryPort {

    private static final String COLUMNS = """
            id, event_id, from_user, to_user, amount_cents, confirmed_at, client_request_id, created_at""";

    private final JdbcClient jdbc;

    @Override
    public Settlement save(Settlement settlement) {
        if (settlement.getId() != null) {
            // Lo único que cambia de una liquidación es la confirmación
            jdbc.sql("UPDATE settlement SET confirmed_at = :confirmedAt WHERE id = :id")
                    .param("id", settlement.getId())
                    .param("confirmedAt", timestamp(settlement.getConfirmedAt()))
                    .update();
            return findById(settlement.getId()).orElseThrow();
        }
        try {
            return jdbc.sql("""
                    INSERT INTO settlement (event_id, from_user, to_user, amount_cents, confirmed_at, client_request_id)
                    VALUES (:eventId, :fromUser, :toUser, :amount, :confirmedAt, :clientRequestId)
                    RETURNING """ + " " + COLUMNS)
                    .param("eventId", settlement.getEventId())
                    .param("fromUser", settlement.getFromUserId())
                    .param("toUser", settlement.getToUserId())
                    .param("amount", settlement.getAmountCents())
                    .param("confirmedAt", timestamp(settlement.getConfirmedAt()))
                    .param("clientRequestId", settlement.getClientRequestId())
                    .query(SettlementPersistenceAdapter::map)
                    .single();
        } catch (DuplicateKeyException e) {
            throw new ClientRequestIdConflictException();
        }
    }

    @Override
    public Optional<Settlement> findById(UUID settlementId) {
        return jdbc.sql("SELECT " + COLUMNS + " FROM settlement WHERE id = :id")
                .param("id", settlementId)
                .query(SettlementPersistenceAdapter::map)
                .optional();
    }

    @Override
    public Optional<Settlement> findByClientRequestId(UUID clientRequestId) {
        return jdbc.sql("SELECT " + COLUMNS + " FROM settlement WHERE client_request_id = :clientRequestId")
                .param("clientRequestId", clientRequestId)
                .query(SettlementPersistenceAdapter::map)
                .optional();
    }

    @Override
    public List<Settlement> findByEvent(UUID eventId) {
        return jdbc.sql("SELECT " + COLUMNS + " FROM settlement WHERE event_id = :eventId ORDER BY created_at DESC, id")
                .param("eventId", eventId)
                .query(SettlementPersistenceAdapter::map)
                .list();
    }

    @Override
    public List<Settlement> findPendingByEvent(UUID eventId) {
        return jdbc.sql("SELECT " + COLUMNS + """
                 FROM settlement
                WHERE event_id = :eventId AND confirmed_at IS NULL
                ORDER BY created_at DESC, id
                """)
                .param("eventId", eventId)
                .query(SettlementPersistenceAdapter::map)
                .list();
    }

    @Override
    public void delete(Settlement settlement) {
        jdbc.sql("DELETE FROM settlement WHERE id = :id").param("id", settlement.getId()).update();
    }

    private static Settlement map(ResultSet rs, int rowNum) throws SQLException {
        return new Settlement(
                rs.getObject("id", UUID.class),
                rs.getObject("event_id", UUID.class),
                rs.getObject("from_user", UUID.class),
                rs.getObject("to_user", UUID.class),
                rs.getLong("amount_cents"),
                instant(rs, "confirmed_at"),
                rs.getObject("client_request_id", UUID.class),
                instant(rs, "created_at"));
    }
}
