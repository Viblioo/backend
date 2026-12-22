package com.revibe.backend.application.service.album;

import com.revibe.backend.application.ports.input.album.CleanupAbandonedUploadsUseCase;
import com.revibe.backend.application.ports.output.album.PhotoRepositoryPort;
import com.revibe.backend.domain.model.Photo;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Subidas que se pidieron y nunca se confirmaron (la app se cerró, falló la red...). Primero se borran los ficheros (el
 * vídeo y su portada), por si llegaron a subirse; la fila solo si eso salió bien, para reintentarlo en la siguiente
 * pasada.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CleanupAbandonedUploadsService implements CleanupAbandonedUploadsUseCase {

    private final PhotoRepositoryPort photoRepository;
    private final StoredFileRemover fileRemover;
    private final AlbumSettings settings;
    private final Clock clock;

    @Override
    @Transactional
    public int cleanup() {
        Instant now = Instant.now(clock);
        List<Photo> abandoned = photoRepository.findAbandoned(now.minus(settings.pendingTtl()),
                settings.cleanupBatchSize());

        List<UUID> removed = abandoned.stream()
                .filter(photo -> photo.isAbandoned(now, settings.pendingTtl()))
                .filter(this::removeFiles)
                .map(Photo::getId)
                .toList();
        if (!removed.isEmpty()) {
            photoRepository.deleteAll(removed);
            log.info("Limpiadas {} subidas abandonadas del álbum", removed.size());
        }
        return removed.size();
    }

    /** Borra el fichero y, si es un vídeo, su portada. true solo si se borraron todos. */
    private boolean removeFiles(Photo photo) {
        boolean all = true;
        for (String key : photo.storedKeys()) {
            all &= fileRemover.removeNow(key);
        }
        return all;
    }
}
