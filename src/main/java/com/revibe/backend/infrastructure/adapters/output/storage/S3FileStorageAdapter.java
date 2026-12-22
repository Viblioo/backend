package com.revibe.backend.infrastructure.adapters.output.storage;

import com.revibe.backend.application.ports.output.storage.FileStoragePort;
import com.revibe.backend.application.ports.output.storage.PresignedUpload;
import com.revibe.backend.application.ports.output.storage.StoredObject;
import com.revibe.backend.infrastructure.config.StorageProperties;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;
import software.amazon.awssdk.services.s3.presigner.model.PresignedPutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;

/**
 * FileStoragePort sobre la API S3: RustFS en local y Cloudflare R2 en producción. El bucket es privado: la app sube y
 * descarga con URLs firmadas que caducan, nunca a través del backend.
 */
@Component
@RequiredArgsConstructor
public class S3FileStorageAdapter implements FileStoragePort {

    private final S3Client s3;
    private final S3Presigner presigner;
    private final StorageProperties properties;

    @Override
    @Nullable
    public String getUrl(@Nullable
    String key) {
        if (key == null || key.isBlank()) {
            return null;
        }
        GetObjectRequest get = GetObjectRequest.builder().bucket(properties.bucket()).key(key.strip()).build();
        return presigner.presignGetObject(GetObjectPresignRequest.builder()
                .signatureDuration(properties.downloadUrlTtl())
                .getObjectRequest(get)
                .build())
                .url()
                .toString();
    }

    @Override
    public PresignedUpload createUploadUrl(String key, String contentType, long sizeBytes) {
        // Content-Type y Content-Length entran en la firma: si la app sube otro tipo u otro tamaño, el almacén
        // responde 403 y el fichero no llega a guardarse
        PutObjectRequest put = PutObjectRequest.builder()
                .bucket(properties.bucket())
                .key(key)
                .contentType(contentType)
                .contentLength(sizeBytes)
                .build();
        PresignedPutObjectRequest presigned = presigner.presignPutObject(PutObjectPresignRequest.builder()
                .signatureDuration(properties.uploadUrlTtl())
                .putObjectRequest(put)
                .build());
        return new PresignedUpload(presigned.url().toString(), "PUT", Map.of("Content-Type", contentType),
                presigned.expiration());
    }

    @Override
    public Optional<StoredObject> stat(String key) {
        try {
            HeadObjectResponse head = s3.headObject(builder -> builder.bucket(properties.bucket()).key(key));
            return Optional.of(new StoredObject(head.contentLength(), head.contentType()));
        } catch (NoSuchKeyException e) {
            return Optional.empty();
        } catch (S3Exception e) {
            // HEAD no tiene cuerpo: algunos almacenes devuelven un 404 genérico en vez de NoSuchKey
            if (e.statusCode() == 404) {
                return Optional.empty();
            }
            throw e;
        }
    }

    @Override
    public byte[] readRange(String key, long offset, int length) {
        if (length < 1 || offset < 0) {
            return new byte[0];
        }
        try {
            return s3.getObjectAsBytes(builder -> builder.bucket(properties.bucket())
                    .key(key)
                    .range("bytes=" + offset + "-" + (offset + length - 1)))
                    .asByteArray();
        } catch (NoSuchKeyException e) {
            return new byte[0];
        } catch (S3Exception e) {
            // 416: el offset está más allá del final del fichero
            if (e.statusCode() == 404 || e.statusCode() == 416) {
                return new byte[0];
            }
            throw e;
        }
    }

    @Override
    public void delete(String key) {
        // DELETE en S3 es idempotente: si ya no existe, no falla
        s3.deleteObject(builder -> builder.bucket(properties.bucket()).key(key));
    }
}
