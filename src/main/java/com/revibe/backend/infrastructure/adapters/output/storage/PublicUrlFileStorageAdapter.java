package com.revibe.backend.infrastructure.adapters.output.storage;

import com.revibe.backend.application.ports.output.storage.FileStoragePort;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Component;

/**
 * Provisional hasta tener R2: construye la URL pública como {@code base-url + "/" + key}. Cuando haya bucket privado,
 * se sustituye por un adaptador que genere URLs firmadas, sin tocar los casos de uso.
 */
@Component
public class PublicUrlFileStorageAdapter implements FileStoragePort {

    private final String baseUrl;

    public PublicUrlFileStorageAdapter(@Value("${revibe.storage.public-base-url}")
    String baseUrl) {
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
    }

    @Override
    @Nullable
    public String getUrl(@Nullable
    String key) {
        if (key == null || key.isBlank()) {
            return null;
        }
        // Cada tramo de la key codificado por separado: las "/" se mantienen, los espacios y raros no rompen la URL
        String path = Arrays.stream(key.strip().split("/"))
                .map(segment -> URLEncoder.encode(segment, StandardCharsets.UTF_8).replace("+", "%20"))
                .collect(Collectors.joining("/"));
        return baseUrl + "/" + path;
    }
}
