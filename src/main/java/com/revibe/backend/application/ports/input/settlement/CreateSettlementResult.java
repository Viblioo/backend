package com.revibe.backend.application.ports.input.settlement;

import com.revibe.backend.domain.model.Settlement;

/**
 * @param created
 *            false si era un reintento con el mismo clientRequestId
 */
public record CreateSettlementResult(Settlement settlement, String currency, boolean created) {
}
