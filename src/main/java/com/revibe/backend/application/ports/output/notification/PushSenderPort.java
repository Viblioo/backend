package com.revibe.backend.application.ports.output.notification;

import java.util.List;

/** Envío de push a móviles. */
public interface PushSenderPort {

    /** Manda el mismo mensaje a todos los tokens. No lanza excepción por un token que falla: lo dice el resultado. */
    List<PushResult> send(List<String> pushTokens, PushMessage message);
}
