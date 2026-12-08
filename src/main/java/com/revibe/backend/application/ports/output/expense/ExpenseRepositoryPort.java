package com.revibe.backend.application.ports.output.expense;

import com.revibe.backend.domain.model.Expense;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ExpenseRepositoryPort {

    /**
     * Inserta o actualiza el gasto con sus filas de expense_share (al actualizar las sustituye). Si el clientRequestId
     * ya existe (dos reintentos a la vez), ClientRequestIdConflictException.
     */
    Expense save(Expense expense);

    /** Lo devuelve aunque esté borrado: el servicio decide. */
    Optional<Expense> findById(UUID expenseId);

    Optional<Expense> findByClientRequestId(UUID clientRequestId);

    /** Sin borrados, con sus shares, de spent_at y created_at más reciente a más antiguo. */
    List<Expense> findActiveByEvent(UUID eventId);

    /** Si el evento tiene algún gasto sin borrar (para no dejar cambiar la moneda). */
    boolean existsActiveByEvent(UUID eventId);
}
