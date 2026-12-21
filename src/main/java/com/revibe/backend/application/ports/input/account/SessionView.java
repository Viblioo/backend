package com.revibe.backend.application.ports.input.account;

import com.revibe.backend.application.ports.output.security.SessionInfo;

/** Una sesión abierta y si es la que está haciendo la petición. */
public record SessionView(SessionInfo session, boolean current) {
}
