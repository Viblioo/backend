package com.revibe.backend.application.service.notification;

import com.revibe.backend.application.ports.output.notification.PushMessage;
import com.revibe.backend.application.ports.output.notification.PushResult;
import com.revibe.backend.application.ports.output.notification.PushSenderPort;
import com.revibe.backend.application.ports.output.notification.UserDeviceRepositoryPort;
import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Manda un push a todos los móviles de unos usuarios y limpia los tokens que ya no valen. */
@Component
@RequiredArgsConstructor
public class PushDispatcher {

    private final UserDeviceRepositoryPort devices;
    private final PushSenderPort sender;
    private final Clock clock;

    /** Quien tenga {@code prefKey} a false en sus preferencias no lo recibe. */
    public void send(Collection<UUID> userIds, String prefKey, PushMessage message) {
        if (userIds.isEmpty()) {
            return;
        }
        List<String> tokens = devices.findPushTokens(userIds, prefKey);
        if (tokens.isEmpty()) {
            return;
        }
        List<PushResult> results = sender.send(tokens, message);
        List<String> invalid = tokensWith(results, PushResult.Status.INVALID_TOKEN);
        if (!invalid.isEmpty()) {
            devices.deleteTokens(invalid);
        }
        List<String> failed = tokensWith(results, PushResult.Status.FAILED);
        if (!failed.isEmpty()) {
            devices.markFailed(failed, Instant.now(clock));
        }
    }

    private static List<String> tokensWith(List<PushResult> results, PushResult.Status status) {
        return results.stream().filter(r -> r.status() == status).map(PushResult::pushToken).toList();
    }
}
