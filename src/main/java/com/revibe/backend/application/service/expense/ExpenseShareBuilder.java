package com.revibe.backend.application.service.expense;

import com.revibe.backend.domain.exception.InvalidExpenseDataException;
import com.revibe.backend.domain.model.ExpenseShare;
import com.revibe.backend.domain.model.ExpenseSplitter;
import com.revibe.backend.domain.model.SplitType;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Lo que comparten crear y editar un gasto: comprobar quién puede estar en el reparto y calcularlo. */
@Component
public class ExpenseShareBuilder {

    /**
     * @param participantIds
     *            solo EQUAL; null o vacío = todos los de {@code everyone}
     * @param shares
     *            solo EXACT
     * @param allowed
     *            quién puede estar en el reparto
     * @param everyone
     *            a quién se reparte si EQUAL llega sin lista (los aceptados)
     */
    public List<ExpenseShare> build(SplitType splitType, long amountCents, List<UUID> participantIds,
            List<ExpenseShare> shares, Set<UUID> allowed, Collection<UUID> everyone) {
        if (splitType == null) {
            throw new InvalidExpenseDataException("splitType", "Indica cómo se reparte el gasto");
        }
        return switch (splitType) {
            case EQUAL -> {
                if (shares != null && !shares.isEmpty()) {
                    throw new InvalidExpenseDataException("shares", "En un reparto a partes iguales no van importes");
                }
                Collection<UUID> between = participantIds == null || participantIds.isEmpty()
                        ? everyone
                        : participantIds;
                between.forEach(userId -> requireAllowed(userId, allowed, "participantIds"));
                yield ExpenseSplitter.equal(amountCents, between);
            }
            case EXACT -> {
                if (participantIds != null && !participantIds.isEmpty()) {
                    throw new InvalidExpenseDataException("participantIds",
                            "En un reparto por importes la lista va en shares");
                }
                if (shares != null) {
                    shares.forEach(share -> requireAllowed(share.userId(), allowed, "shares"));
                }
                yield ExpenseSplitter.exact(amountCents, shares);
            }
        };
    }

    private static void requireAllowed(UUID userId, Set<UUID> allowed, String field) {
        if (userId == null || !allowed.contains(userId)) {
            throw new InvalidExpenseDataException(field, "Solo se puede repartir entre participantes del plan");
        }
    }
}
