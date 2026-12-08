package com.revibe.backend.application.ports.input.expense;

import com.revibe.backend.domain.model.Settlement;
import com.revibe.backend.domain.model.Transfer;
import com.revibe.backend.domain.model.UserBalance;
import java.util.List;

/**
 * Pantalla de balances del Tricount.
 *
 * @param totalCents
 *            bote: suma de los gastos no borrados
 * @param averagePerPersonCents
 *            bote / participantes aceptados
 * @param myBalanceCents
 *            el del que mira; positivo = le deben
 * @param balances
 *            todos los aceptados (aunque estén a 0) y quien ya no está pero tiene movimientos
 * @param suggestedTransfers
 *            lo mínimo para saldarlo todo (DebtSimplifier); no cuenta las pendientes
 * @param pendingSettlements
 *            pagos registrados por el deudor que el acreedor aún no ha confirmado
 */
public record BalanceSummary(String currency, long totalCents, int expenseCount, long averagePerPersonCents,
        long myBalanceCents, List<UserBalance> balances, List<Transfer> suggestedTransfers,
        List<Settlement> pendingSettlements) {
}
