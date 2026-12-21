package com.revibe.backend.application.ports.input.settlement;

import com.revibe.backend.domain.model.Settlement;

/**
 * @param currency
 *            la del evento: la tabla settlement no la guarda
 */
public record SettlementView(Settlement settlement, String currency) {
}
