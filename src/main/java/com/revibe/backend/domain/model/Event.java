package com.revibe.backend.domain.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class Event {

    private UUID id;
    private UUID ownerId;
    private String title;
    private String description;
    private short categoryId; // int2
    private String placeName;
    private BigDecimal lat; // numeric(9,6)
    private BigDecimal lon; // numeric(9,6)
    private Instant startsAt; // timestamptz
    private Instant endsAt;
    private EventVisibility visibility; // 'private' | 'friends' | 'public'
    private Integer maxParticipants; // int4
    private String coverKey;
    private String currency; // char(3), p. ej. "EUR"
    private EventStatus status; // 'active' | 'cancelled'
    private Instant createdAt;
    private Instant updatedAt;

    public void update(String title, String description, String placeName, BigDecimal lat, BigDecimal lon,
            Instant startsAt, Instant endsAt, EventVisibility visibility, Integer maxParticipants,
            String coverKey, String currency, Short categoryId) {
        this.title = ifNotNull(title, this.title);
        this.description = ifNotNull(description, this.description);
        this.placeName = ifNotNull(placeName, this.placeName);
        this.lat = ifNotNull(lat, this.lat);
        this.lon = ifNotNull(lon, this.lon);
        this.startsAt = ifNotNull(startsAt, this.startsAt);
        this.endsAt = ifNotNull(endsAt, this.endsAt);
        this.visibility = ifNotNull(visibility, this.visibility);
        this.maxParticipants = ifNotNull(maxParticipants, this.maxParticipants);
        this.coverKey = ifNotNull(coverKey, this.coverKey);
        this.currency = ifNotNull(currency, this.currency);
        this.categoryId = ifNotNull(categoryId, this.categoryId);
    }

    private <T> T ifNotNull(T value, T defaultValue) {
        return value != null ? value : defaultValue;
    }
}
