package com.revibe.backend.application.ports.input.discovery;

/** Por qué se sugiere a alguien: lo que se enseña debajo del nombre. */
public enum SuggestionReason {
    /** Te sigue y tú no. */
    FOLLOWS_YOU,
    /** Le sigue gente a la que sigues. */
    MUTUAL_FOLLOWS,
    /** Habéis estado en algún plan juntos. */
    SHARED_PLANS,
    /** Nada en común: es de las cuentas con más seguidores. */
    POPULAR
}
