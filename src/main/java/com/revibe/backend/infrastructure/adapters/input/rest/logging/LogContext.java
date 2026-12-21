package com.revibe.backend.infrastructure.adapters.input.rest.logging;

import java.util.UUID;
import org.slf4j.MDC;

/**
 * Claves del MDC que salen en cada línea de log (ver logging.pattern.level en application.yaml).
 */
public final class LogContext {

    public static final String REQUEST_ID = "requestId";
    public static final String USER_ID = "userId";

    private LogContext() {
    }

    public static void setUser(UUID userId) {
        MDC.put(USER_ID, userId.toString());
    }

    public static void clear() {
        MDC.remove(REQUEST_ID);
        MDC.remove(USER_ID);
    }
}
