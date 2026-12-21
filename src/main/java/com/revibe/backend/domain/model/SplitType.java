package com.revibe.backend.domain.model;

/**
 * Cómo se reparte un gasto. La tabla también admite 'shares' (por partes), pero no se usa: expense_share solo guarda
 * importes, no los pesos, así que al editar se perderían.
 */
public enum SplitType {
    EQUAL, EXACT
}
