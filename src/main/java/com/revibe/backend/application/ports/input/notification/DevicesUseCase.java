package com.revibe.backend.application.ports.input.notification;

import java.util.UUID;

/** Móviles a los que se mandan los push. */
public interface DevicesUseCase {

    /** Registra el móvil o actualiza sus datos. Si el token era de otro usuario, pasa a ser de este. */
    void register(RegisterDeviceCommand command);

    /** Deja de mandar push a ese móvil (al cerrar sesión). No hace nada si el token no es de este usuario. */
    void unregister(UUID userId, String pushToken);
}
