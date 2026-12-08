package com.revibe.backend.application.ports.input.album;

import com.revibe.backend.application.ports.output.album.GalleryCursor;
import java.util.UUID;
import org.springframework.lang.Nullable;

/**
 * @param after
 *            null = primera página (las más recientes)
 * @param limit
 *            null = tamaño por defecto
 */
public record GetAlbumQuery(UUID eventId, UUID userId, @Nullable
GalleryCursor after, @Nullable
Integer limit) {
}
