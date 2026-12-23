package com.revibe.backend.application.service.album;

import com.revibe.backend.domain.model.PhotoUploadRules;
import java.time.Duration;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Configuración del álbum (revibe.album) que comparten sus casos de uso. */
@Component
public class AlbumSettings {

    private final PhotoUploadRules rules;
    private final Duration pendingTtl;
    private final int pageSizeDefault;
    private final int pageSizeMax;
    private final int cleanupBatchSize;

    public AlbumSettings(@Value("${revibe.album.allowed-content-types}")
    String allowedContentTypes,
            @Value("${revibe.album.max-photo-bytes}")
            long maxPhotoBytes,
            @Value("${revibe.album.max-video-bytes}")
            long maxVideoBytes,
            @Value("${revibe.album.max-video-seconds}")
            int maxVideoSeconds,
            @Value("${revibe.album.max-pending-per-user}")
            int maxPendingPerUser,
            @Value("${revibe.album.max-per-request}")
            int maxPerRequest,
            @Value("${revibe.album.capture-max-age-minutes}")
            int captureMaxAgeMinutes,
            @Value("${revibe.album.pending-ttl-minutes}")
            int pendingTtlMinutes,
            @Value("${revibe.album.page-size-default}")
            int pageSizeDefault,
            @Value("${revibe.album.page-size-max}")
            int pageSizeMax,
            @Value("${revibe.album.cleanup-batch-size}")
            int cleanupBatchSize) {
        Set<String> types = Arrays.stream(allowedContentTypes.split(","))
                .map(String::strip)
                .filter(type -> !type.isEmpty())
                .collect(Collectors.toUnmodifiableSet());
        this.rules = new PhotoUploadRules(types, maxPhotoBytes, maxVideoBytes, Duration.ofSeconds(maxVideoSeconds),
                maxPendingPerUser, maxPerRequest, Duration.ofMinutes(captureMaxAgeMinutes));
        this.pendingTtl = Duration.ofMinutes(pendingTtlMinutes);
        this.pageSizeDefault = pageSizeDefault;
        this.pageSizeMax = pageSizeMax;
        this.cleanupBatchSize = cleanupBatchSize;
    }

    public PhotoUploadRules rules() {
        return rules;
    }

    /** Tiempo que tiene la app para confirmar una subida desde que la pidió. Después se considera abandonada. */
    public Duration pendingTtl() {
        return pendingTtl;
    }

    public int resolvePageSize(Integer requested) {
        if (requested == null || requested < 1) {
            return pageSizeDefault;
        }
        return Math.min(requested, pageSizeMax);
    }

    public int cleanupBatchSize() {
        return cleanupBatchSize;
    }
}
