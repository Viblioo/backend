package com.revibe.backend.application.ports.output.account;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Borrado de cuenta en la BD. La fila de users se queda (gastos, mensajes del chat y fotos de otros apuntan a ella)
 * pero sin ningún dato personal; lo demás del usuario se borra o se cierra.
 */
public interface AccountDeletionPort {

    /**
     * Anonimiza la cuenta y borra sus relaciones, ajustes, 2FA, dispositivos, publicaciones y fotos; cancela los planes
     * futuros que organiza y le saca de los planes futuros en los que estaba. Todo en la transacción actual.
     *
     * @return keys del almacén que hay que borrar (fotos y avatar) cuando la transacción se confirme
     */
    List<String> anonymize(UUID userId, Instant now);
}
