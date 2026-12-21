package com.revibe.backend.infrastructure.adapters.input.scheduler;

import com.revibe.backend.application.ports.input.auth.CleanupPendingAccountsUseCase;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Borra cada noche las cuentas que nunca se activaron. Se cambia con revibe.activation.cleanup-cron. Con varias
 * instancias da igual que se ejecute en todas: borrar dos veces no rompe nada.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PendingAccountCleanupScheduler {

    private final CleanupPendingAccountsUseCase cleanupPendingAccounts;

    @Scheduled(cron = "${revibe.activation.cleanup-cron:0 30 3 * * *}")
    public void run() {
        try {
            cleanupPendingAccounts.cleanup();
        } catch (RuntimeException e) {
            log.error("Limpieza de cuentas sin activar fallida", e);
        }
    }
}
