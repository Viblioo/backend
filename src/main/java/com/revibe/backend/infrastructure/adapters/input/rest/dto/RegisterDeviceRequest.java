package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import com.revibe.backend.application.ports.input.notification.RegisterDeviceCommand;
import com.revibe.backend.domain.model.DevicePlatform;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.UUID;

/** Body de PUT /api/v1/users/me/devices. */
public record RegisterDeviceRequest(
        @Schema(example = "android") @NotNull @Pattern(regexp = "android|ios", message = "Tiene que ser android o ios")
        String platform,
        @Schema(description = "Token de Firebase Cloud Messaging del móvil") @NotBlank @Size(max = 2048)
        String pushToken,
        @Schema(example = "Pixel 9") @Size(max = 100)
        String deviceName,
        @Schema(example = "1.4.0") @Size(max = 20)
        String appVersion) {

    public RegisterDeviceCommand toCommand(UUID userId) {
        return new RegisterDeviceCommand(userId, DevicePlatform.fromKey(platform), pushToken.strip(), deviceName,
                appVersion);
    }

    // Que el token no salga en los logs
    @Override
    public String toString() {
        return "RegisterDeviceRequest[platform=%s]".formatted(platform);
    }
}
