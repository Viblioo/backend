package com.revibe.backend.application.ports.output.expense;

import com.revibe.backend.domain.model.Settlement;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SettlementRepositoryPort {

    /** Si el clientRequestId ya existe (dos reintentos a la vez), ClientRequestIdConflictException. */
    Settlement save(Settlement settlement);

    Optional<Settlement> findById(UUID settlementId);

    Optional<Settlement> findByClientRequestId(UUID clientRequestId);

    /** Todas las del evento, la más nueva primero. */
    List<Settlement> findByEvent(UUID eventId);

    /** Solo las pendientes (confirmed_at null), la más nueva primero. */
    List<Settlement> findPendingByEvent(UUID eventId);

    /** Borrado de verdad: solo se usa con pendientes, que nunca contaron en el balance. */
    void delete(Settlement settlement);
}
