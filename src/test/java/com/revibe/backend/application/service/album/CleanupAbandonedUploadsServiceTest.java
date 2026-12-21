package com.revibe.backend.application.service.album;

import static com.revibe.backend.application.service.album.AlbumFixtures.DURING;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.revibe.backend.application.ports.output.album.PhotoRepositoryPort;
import com.revibe.backend.application.ports.output.storage.FileStoragePort;
import com.revibe.backend.domain.model.Photo;
import com.revibe.backend.domain.model.PhotoStatus;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CleanupAbandonedUploadsServiceTest {

    private static final Instant NOW = DURING.plusSeconds(7200);

    @Mock
    private PhotoRepositoryPort photoRepository;
    @Mock
    private FileStoragePort fileStorage;

    private CleanupAbandonedUploadsService service;

    @BeforeEach
    void setUp() {
        service = new CleanupAbandonedUploadsService(photoRepository, new StoredFileRemover(fileStorage),
                AlbumFixtures.settings(), Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void removesFileThenRowAndRetriesFailuresNextTime() {
        Photo ok = abandoned();
        Photo storageDown = abandoned();
        when(photoRepository.findAbandoned(NOW.minusSeconds(3600), 200)).thenReturn(List.of(ok, storageDown));
        // lenient: con stubs estrictos, la llamada con la otra key lanzaría y la tragaría StoredFileRemover
        lenient().doThrow(new IllegalStateException("caído")).when(fileStorage).delete(storageDown.getStorageKey());

        assertThat(service.cleanup()).isEqualTo(1);
        verify(fileStorage).delete(ok.getStorageKey());
        verify(photoRepository).deleteAll(List.of(ok.getId()));
    }

    @Test
    void nothingToDo() {
        when(photoRepository.findAbandoned(NOW.minusSeconds(3600), 200)).thenReturn(List.of());

        assertThat(service.cleanup()).isZero();
        verify(photoRepository, never()).deleteAll(ArgumentMatchers.any());
    }

    private static Photo abandoned() {
        return AlbumFixtures.photo(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), PhotoStatus.PROCESSING,
                DURING);
    }
}
