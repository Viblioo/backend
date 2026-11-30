package com.revibe.backend.application.service.auth;

import com.revibe.backend.application.ports.output.security.TotpPort;
import com.revibe.backend.application.ports.output.security.UsedTotpCodePort;
import java.util.OptionalLong;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Comprobación de un código TOTP que comparten activar la 2FA y el login: correcto y no usado antes. */
@Component
@RequiredArgsConstructor
public class TwoFactorCodeChecker {

    private final TotpPort totp;
    private final UsedTotpCodePort usedCodes;

    /** True si el código es válido para el secreto y no se había usado. Si lo es, queda gastado. */
    public boolean matches(UUID userId, String secret, String code) {
        OptionalLong step = totp.verify(secret, code);
        return step.isPresent() && usedCodes.markUsed(userId, step.getAsLong());
    }
}
