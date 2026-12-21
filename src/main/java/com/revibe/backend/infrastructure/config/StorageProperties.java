package com.revibe.backend.infrastructure.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Almacén de ficheros S3 compatible (revibe.storage): RustFS en local, Cloudflare R2 en producción. Pasar de uno a otro
 * es cambiar estas propiedades, no el código.
 *
 * @param endpoint
 *            con el que habla el backend (HEAD, DELETE). En local http://localhost:9000
 * @param publicEndpoint
 *            el que va dentro de las URLs firmadas, con el que llega el móvil. El host forma parte de la firma: en el
 *            emulador de Android es http://10.0.2.2:9000; en R2, el mismo que endpoint
 * @param region
 *            us-east-1 en RustFS, auto en R2
 * @param uploadUrlTtl
 *            validez de una URL de subida; tiene que ser menor que revibe.album.pending-ttl-minutes
 * @param downloadUrlTtl
 *            validez de una URL de descarga
 */
@ConfigurationProperties("revibe.storage")
public record StorageProperties(String endpoint, String publicEndpoint, String region, String bucket,
        String accessKey, String secretKey, boolean pathStyle, Duration uploadUrlTtl, Duration downloadUrlTtl) {

    // Las claves no salen en los logs ni en /actuator
    @Override
    public String toString() {
        return "StorageProperties[endpoint=%s, publicEndpoint=%s, region=%s, bucket=%s]".formatted(endpoint,
                publicEndpoint, region, bucket);
    }
}
