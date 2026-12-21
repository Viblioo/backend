package com.revibe.backend.application.ports.input.notification;

import com.revibe.backend.domain.model.DevicePlatform;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record RegisterDeviceCommand(UUID userId, DevicePlatform platform, String pushToken, @Nullable
String deviceName, @Nullable
String appVersion) {

    // Con el token se pueden mandar push a ese móvil: que no salga en los logs
    @Override
    public String toString() {
        return "RegisterDeviceCommand[userId=%s, platform=%s]".formatted(userId, platform);
    }
}
