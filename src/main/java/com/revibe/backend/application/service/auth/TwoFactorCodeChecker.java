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
    private final BackupCodes backupCodes;

    /** True si el código es válido para el secreto y no se había usado. Si lo es, queda gastado. */
    public boolean matches(UUID userId, String secret, String code) {
        OptionalLong step = totp.verify(secret, code);
        return step.isPresent() && usedCodes.markUsed(userId, step.getAsLong());
    }

    /**
     * Como {@link #matches} pero aceptando también un código de respaldo (que queda gastado). Para el login y para
     * desactivar la 2FA: justo cuando se ha perdido el móvil.
     */
    public boolean matchesCodeOrBackup(UUID userId, String secret, String code) {
        if (BackupCodes.looksLikeBackupCode(code)) {
            return backupCodes.consume(userId, code);
        }
        return matches(userId, secret, code);
    }
}
