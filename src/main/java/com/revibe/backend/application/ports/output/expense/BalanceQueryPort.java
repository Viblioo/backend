package com.revibe.backend.application.ports.output.expense;

import java.util.UUID;

/** SQL a mano: sumas por usuario de gastos, repartos y liquidaciones de un evento. */
public interface BalanceQueryPort {

    /**
     * Gastos no borrados y liquidaciones confirmadas. En los balances sale cada usuario que pagó, debe o tiene
     * liquidaciones en el evento, siga o no en él.
     */
    BalanceSnapshot load(UUID eventId);
}
