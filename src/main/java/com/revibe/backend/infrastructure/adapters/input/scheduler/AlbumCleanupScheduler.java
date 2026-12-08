package com.revibe.backend.infrastructure.adapters.input.scheduler;

import com.revibe.backend.application.ports.input.album.CleanupAbandonedUploadsUseCase;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Limpia cada hora las subidas al álbum que se pidieron y nunca se confirmaron. Se cambia con
 * revibe.album.cleanup-cron. Con varias instancias da igual que se ejecute en todas: borrar dos veces no rompe nada.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AlbumCleanupScheduler {

    private final CleanupAbandonedUploadsUseCase cleanupAbandonedUploads;

    @Scheduled(cron = "${revibe.album.cleanup-cron:0 15 * * * *}")
    public void run() {
        try {
            cleanupAbandonedUploads.cleanup();
        } catch (RuntimeException e) {
            log.error("Limpieza de subidas del álbum fallida", e);
        }
    }
}
