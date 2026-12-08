package com.revibe.backend.infrastructure.adapters.output.persistence.postgres;

import com.revibe.backend.application.ports.output.expense.ExpenseRepositoryPort;
import com.revibe.backend.domain.exception.ClientRequestIdConflictException;
import com.revibe.backend.domain.model.Expense;
import com.revibe.backend.domain.model.ExpenseShare;
import com.revibe.backend.domain.model.SplitType;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * expense + expense_share con SQL a mano (JdbcClient). Con JPA, sustituir las filas de expense_share al editar choca
 * con la PK si una persona sigue en el reparto (Hibernate inserta antes de borrar); aquí se borra y se inserta en ese
 * orden, dentro de la transacción del caso de uso.
 */
@Component
@RequiredArgsConstructor
public class ExpensePersistenceAdapter implements ExpenseRepositoryPort {

    private static final String COLUMNS = """
            id, event_id, payer_id, created_by, description, amount_cents, split_type, spent_at, client_request_id,
            created_at, updated_at, deleted_at""";

    private final JdbcClient jdbc;

    @Override
    public Expense save(Expense expense) {
        return expense.getId() == null ? insert(expense) : update(expense);
    }

    private Expense insert(Expense expense) {
        UUID id;
        try {
            id = jdbc
                    .sql("""
                            INSERT INTO expense (event_id, payer_id, created_by, description, amount_cents, split_type,
                                                 spent_at, client_request_id)
                            VALUES (:eventId, :payerId, :createdBy, :description, :amount, :splitType, :spentAt, :clientRequestId)
                            RETURNING id
                            """)
                    .param("eventId", expense.getEventId())
                    .param("payerId", expense.getPayerId())
                    .param("createdBy", expense.getCreatedBy())
                    .param("description", expense.getDescription())
                    .param("amount", expense.getAmountCents())
                    .param("splitType", splitType(expense.getSplitType()))
                    .param("spentAt", expense.getSpentAt())
                    .param("clientRequestId", expense.getClientRequestId())
                    .query(UUID.class)
                    .single();
        } catch (DuplicateKeyException e) {
            // Dos reintentos a la vez con el mismo clientRequestId: el cliente reintenta y recibe el que ganó
            throw new ClientRequestIdConflictException();
        }
        insertShares(id, expense.getShares());
        return findById(id).orElseThrow();
    }

    private Expense update(Expense expense) {
        jdbc.sql("""
                UPDATE expense
                   SET payer_id = :payerId, description = :description, amount_cents = :amount,
                       split_type = :splitType, spent_at = :spentAt, deleted_at = :deletedAt
                 WHERE id = :id
                """)
                .param("id", expense.getId())
                .param("payerId", expense.getPayerId())
                .param("description", expense.getDescription())
                .param("amount", expense.getAmountCents())
                .param("splitType", splitType(expense.getSplitType()))
                .param("spentAt", expense.getSpentAt())
                .param("deletedAt", timestamp(expense.getDeletedAt()))
                .update();
        jdbc.sql("DELETE FROM expense_share WHERE expense_id = :id").param("id", expense.getId()).update();
        insertShares(expense.getId(), expense.getShares());
        return findById(expense.getId()).orElseThrow();
    }

    private void insertShares(UUID expenseId, List<ExpenseShare> shares) {
        for (ExpenseShare share : shares) {
            jdbc.sql("INSERT INTO expense_share (expense_id, user_id, amount_cents) VALUES (:id, :userId, :amount)")
                    .param("id", expenseId)
                    .param("userId", share.userId())
                    .param("amount", share.amountCents())
                    .update();
        }
    }

    @Override
    public Optional<Expense> findById(UUID expenseId) {
        return withShares(jdbc.sql("SELECT " + COLUMNS + " FROM expense WHERE id = :id")
                .param("id", expenseId)
                .query(ExpensePersistenceAdapter::mapExpense)
                .list()).stream().findFirst();
    }

    @Override
    public Optional<Expense> findByClientRequestId(UUID clientRequestId) {
        return withShares(jdbc.sql("SELECT " + COLUMNS + " FROM expense WHERE client_request_id = :clientRequestId")
                .param("clientRequestId", clientRequestId)
                .query(ExpensePersistenceAdapter::mapExpense)
                .list()).stream().findFirst();
    }

    @Override
    public List<Expense> findActiveByEvent(UUID eventId) {
        return withShares(jdbc.sql("SELECT " + COLUMNS + """
                 FROM expense
                WHERE event_id = :eventId AND deleted_at IS NULL
                ORDER BY spent_at DESC, created_at DESC, id
                """)
                .param("eventId", eventId)
                .query(ExpensePersistenceAdapter::mapExpense)
                .list());
    }

    @Override
    public boolean existsActiveByEvent(UUID eventId) {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM expense WHERE event_id = :eventId AND deleted_at IS NULL)")
                .param("eventId", eventId)
                .query(Boolean.class)
                .single();
    }

    /** Las filas de expense vienen sin shares: una sola consulta más para todas, nada de N+1. */
    private List<Expense> withShares(List<Expense> expenses) {
        if (expenses.isEmpty()) {
            return expenses;
        }
        Map<UUID, List<ExpenseShare>> sharesByExpense = new LinkedHashMap<>();
        expenses.forEach(e -> sharesByExpense.put(e.getId(), new ArrayList<>()));
        jdbc.sql("""
                SELECT expense_id, user_id, amount_cents
                  FROM expense_share
                 WHERE expense_id IN (:ids)
                 ORDER BY expense_id, user_id
                """)
                .param("ids", sharesByExpense.keySet())
                .query((rs, rowNum) -> {
                    sharesByExpense.get(rs.getObject("expense_id", UUID.class))
                            .add(new ExpenseShare(rs.getObject("user_id", UUID.class), rs.getLong("amount_cents")));
                    return null;
                })
                .list();
        return expenses.stream()
                .map(e -> new Expense(e.getId(), e.getEventId(), e.getPayerId(), e.getCreatedBy(), e.getDescription(),
                        e.getAmountCents(), e.getSplitType(), e.getSpentAt(), e.getClientRequestId(),
                        e.getCreatedAt(), e.getUpdatedAt(), e.getDeletedAt(),
                        List.copyOf(sharesByExpense.get(e.getId()))))
                .toList();
    }

    private static Expense mapExpense(ResultSet rs, int rowNum) throws SQLException {
        return new Expense(
                rs.getObject("id", UUID.class),
                rs.getObject("event_id", UUID.class),
                rs.getObject("payer_id", UUID.class),
                rs.getObject("created_by", UUID.class),
                rs.getString("description"),
                rs.getLong("amount_cents"),
                SplitType.valueOf(rs.getString("split_type").toUpperCase(Locale.ROOT)),
                rs.getObject("spent_at", java.time.LocalDate.class),
                rs.getObject("client_request_id", UUID.class),
                instant(rs, "created_at"),
                instant(rs, "updated_at"),
                instant(rs, "deleted_at"),
                List.of());
    }

    /** SplitType.EQUAL en Java <-> 'equal' en la columna split_type. */
    private static String splitType(SplitType splitType) {
        return splitType.name().toLowerCase(Locale.ROOT);
    }

    static OffsetDateTime timestamp(Instant instant) {
        return instant == null ? null : OffsetDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    static Instant instant(ResultSet rs, String column) throws SQLException {
        Timestamp ts = rs.getTimestamp(column);
        return ts != null ? ts.toInstant() : null;
    }
}
