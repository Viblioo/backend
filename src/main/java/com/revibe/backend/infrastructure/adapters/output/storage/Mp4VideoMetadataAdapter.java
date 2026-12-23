package com.revibe.backend.infrastructure.adapters.output.storage;

import com.revibe.backend.application.ports.output.storage.FileStoragePort;
import com.revibe.backend.application.ports.output.storage.VideoMetadataPort;
import java.util.OptionalInt;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Duración de los vídeos MP4 del almacén, leyendo solo sus cabeceras con peticiones Range. */
@Component
@RequiredArgsConstructor
public class Mp4VideoMetadataAdapter implements VideoMetadataPort {

    private final FileStoragePort fileStorage;

    @Override
    public OptionalInt durationMs(String key) {
        return Mp4Duration.read((offset, length) -> fileStorage.readRange(key, offset, length));
    }
}
