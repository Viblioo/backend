package com.revibe.backend.application.service.notification;

import com.revibe.backend.application.ports.input.notification.DevicesUseCase;
import com.revibe.backend.application.ports.input.notification.RegisterDeviceCommand;
import com.revibe.backend.application.ports.output.notification.UserDeviceRepositoryPort;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class DevicesService implements DevicesUseCase {

    private final UserDeviceRepositoryPort devices;
    private final Clock clock;

    @Override
    @Transactional
    public void register(RegisterDeviceCommand command) {
        devices.upsert(command, Instant.now(clock));
        // Nunca el token: con él se pueden mandar push a ese móvil
        log.info("Móvil {} registrado para push de {} (app {})", command.platform(), command.userId(),
                command.appVersion());
    }

    @Override
    @Transactional
    public void unregister(UUID userId, String pushToken) {
        devices.delete(userId, pushToken);
        log.info("Móvil dado de baja de los push de {}", userId);
    }
}
