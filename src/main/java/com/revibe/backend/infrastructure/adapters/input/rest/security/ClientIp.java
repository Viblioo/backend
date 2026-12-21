package com.revibe.backend.infrastructure.adapters.input.rest.security;

import jakarta.servlet.http.HttpServletRequest;

/**
 * IP del cliente para los límites de peticiones.
 * <p>
 * Usa getRemoteAddr(), no la cabecera X-Forwarded-For directamente: esa cabecera la puede inventar cualquiera y
 * saltarse el límite. Si la app va detrás de un proxy/balanceador de confianza, activar
 * {@code server.forward-headers-strategy: framework} y Spring pondrá aquí la IP real.
 */
public final class ClientIp {

    private ClientIp() {
    }

    public static String of(HttpServletRequest request) {
        return request.getRemoteAddr();
    }

    /**
     * Nombre del dispositivo para la lista de sesiones: la cabecera X-Device-Name que manda la app ("Pixel 8") o, si no
     * viene, el User-Agent. Es texto del cliente: solo se enseña a su dueño.
     */
    public static String deviceName(HttpServletRequest request) {
        String name = request.getHeader("X-Device-Name");
        return name != null && !name.isBlank() ? name : request.getHeader("User-Agent");
    }
}
