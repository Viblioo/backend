package com.revibe.backend.infrastructure.adapters.output.push;

import com.revibe.backend.application.ports.output.notification.PushMessage;
import com.revibe.backend.application.ports.output.notification.PushResult;
import com.revibe.backend.application.ports.output.notification.PushSenderPort;
import java.util.List;
import lombok.extern.slf4j.Slf4j;

/** Sin Firebase (tests y desarrollo): solo deja constancia en el log, sin el texto ni los tokens. */
@Slf4j
public class LogPushSenderAdapter implements PushSenderPort {

    @Override
    public List<PushResult> send(List<String> pushTokens, PushMessage message) {
        log.info("Push sin enviar a {} móviles (no hay FIREBASE_CREDENTIALS_FILE): {}", pushTokens.size(), message);
        return pushTokens.stream().map(token -> new PushResult(token, PushResult.Status.SENT)).toList();
    }
}
