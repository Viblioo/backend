package com.revibe.backend.infrastructure.adapters.input.rest.logging;

import com.revibe.backend.infrastructure.adapters.input.rest.security.ClientIp;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import java.util.regex.Pattern;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Una línea de log por petición (método, ruta, estado, duración, usuario e IP) y un id de petición en el MDC, para
 * poder seguir en los logs todo lo que pasó en ella.
 * <ul>
 * <li>El id llega en X-Request-Id (si lo manda la app o el proxy y es razonable) o se genera, y se devuelve en la
 * respuesta: si un usuario reporta un error, ese id lleva a sus logs.</li>
 * <li>Solo se registra la ruta, nunca la query: el enlace de activación lleva el código ahí.</li>
 * <li>El health va en DEBUG: Docker lo consulta cada 30 s y llenaría los logs.</li>
 * </ul>
 * Va antes que Spring Security, así que cubre también los 401 y 403.
 */
@Slf4j
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestLoggingFilter extends OncePerRequestFilter {

    public static final String REQUEST_ID_HEADER = "X-Request-Id";

    private static final Pattern VALID_REQUEST_ID = Pattern.compile("^[A-Za-z0-9._-]{8,64}$");

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        String requestId = requestId(req.getHeader(REQUEST_ID_HEADER));
        MDC.put(LogContext.REQUEST_ID, requestId);
        res.setHeader(REQUEST_ID_HEADER, requestId);

        long start = System.nanoTime();
        boolean failed = true;
        try {
            chain.doFilter(req, res);
            failed = false;
        } finally {
            // Si la excepción se escapa del todo, el contenedor responderá 500 aunque aún no lo ponga en res
            logRequest(req, failed ? HttpServletResponse.SC_INTERNAL_SERVER_ERROR : res.getStatus(),
                    (System.nanoTime() - start) / 1_000_000);
            LogContext.clear();
        }
    }

    private static void logRequest(HttpServletRequest req, int status, long millis) {
        String user = MDC.get(LogContext.USER_ID);
        String message = "{} {} -> {} ({} ms) user={} ip={}";
        Object[] args = {req.getMethod(), req.getRequestURI(), status, millis, user == null ? "-" : user,
                ClientIp.of(req)};

        if (status >= 500) {
            log.warn(message, args);
        } else if (req.getRequestURI().startsWith("/actuator/")) {
            log.debug(message, args);
        } else {
            log.info(message, args);
        }
    }

    private static String requestId(String incoming) {
        if (incoming != null && VALID_REQUEST_ID.matcher(incoming).matches()) {
            return incoming;
        }
        return UUID.randomUUID().toString().replace("-", "").substring(0, 16);
    }
}
