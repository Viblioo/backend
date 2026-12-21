package com.revibe.backend.application.service.notification;

import com.revibe.backend.application.ports.input.notification.DevicesUseCase;
import com.revibe.backend.application.ports.input.notification.RegisterDeviceCommand;
import com.revibe.backend.application.ports.output.notification.UserDeviceRepositoryPort;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class DevicesService implements DevicesUseCase {

    private final UserDeviceRepositoryPort devices;
    private final Clock clock;

    @Override
    @Transactional
    public void register(RegisterDeviceCommand command) {
        devices.upsert(command, Instant.now(clock));
    }

    @Override
    @Transactional
    public void unregister(UUID userId, String pushToken) {
        devices.delete(userId, pushToken);
    }
}
