package com.revibe.backend.application.service.album;

import com.revibe.backend.application.ports.output.album.PhotoSummary;
import com.revibe.backend.application.ports.output.user.PublicUser;
import com.revibe.backend.application.service.event.EventMember;
import com.revibe.backend.domain.model.Album;
import com.revibe.backend.domain.model.Event;
import com.revibe.backend.domain.model.EventParticipant;
import com.revibe.backend.domain.model.EventStatus;
import com.revibe.backend.domain.model.EventVisibility;
import com.revibe.backend.domain.model.MediaType;
import com.revibe.backend.domain.model.ParticipantRole;
import com.revibe.backend.domain.model.ParticipantStatus;
import com.revibe.backend.domain.model.Photo;
import com.revibe.backend.domain.model.PhotoStatus;
import java.time.Instant;
import java.util.UUID;

final class AlbumFixtures {

    static final Instant STARTS = Instant.parse("2026-12-12T20:00:00Z");
    static final Instant ENDS = Instant.parse("2026-12-13T02:00:00Z");
    /** Mitad del plan: álbum abierto. */
    static final Instant DURING = Instant.parse("2026-12-12T23:00:00Z");
    static final String HASH = "LEHV6nWB2yk8pyo0adR*.7kCMdnj";

    private AlbumFixtures() {
    }

    static AlbumSettings settings() {
        return new AlbumSettings("image/jpeg, image/png,image/webp,image/heic,video/mp4", 15 * 1024 * 1024,
                40 * 1024 * 1024, 30, 20, 10, 10, 60, 30, 100, 200);
    }

    static Event event(UUID eventId, EventStatus status) {
        return new Event(eventId, UUID.randomUUID(), "Cena", null, (short) 1, null, null, null, STARTS, ENDS,
                EventVisibility.PRIVATE, null, null, "EUR", status, null, null);
    }

    static EventParticipant participant(UUID eventId, UUID userId, ParticipantRole role) {
        return new EventParticipant(eventId, userId, role, ParticipantStatus.ACCEPTED, null, null, null, null, null);
    }

    static EventMember member(UUID eventId, UUID userId) {
        return new EventMember(event(eventId, EventStatus.ACTIVE),
                participant(eventId, userId, ParticipantRole.MEMBER));
    }

    static Album album(UUID albumId, UUID eventId) {
        return new Album(albumId, eventId, STARTS);
    }

    static Photo photo(UUID albumId, UUID eventId, UUID uploaderId, PhotoStatus status, Instant createdAt) {
        UUID id = UUID.randomUUID();
        boolean ready = status == PhotoStatus.READY;
        return new Photo(id, albumId, uploaderId, Photo.storageKeyFor(eventId, id, "jpg"), "image/jpeg", 1000,
                ready ? 100 : null, ready ? 80 : null, ready ? HASH : null, status, 0, 0, createdAt,
                ready ? createdAt : null, MediaType.PHOTO, null, null, createdAt);
    }

    /** Un vídeo de 12 s con su portada, sin confirmar. */
    static Photo video(UUID albumId, UUID eventId, UUID uploaderId, Instant createdAt) {
        UUID id = UUID.randomUUID();
        return new Photo(id, albumId, uploaderId, Photo.storageKeyFor(eventId, id, "mp4"), "video/mp4", 5_000_000,
                null, null, null, PhotoStatus.PROCESSING, 0, 0, createdAt, null, MediaType.VIDEO, 12_000,
                Photo.posterKeyFor(eventId, id, "jpg"), createdAt);
    }

    static PhotoSummary summary(UUID uploaderId, Instant uploadedAt) {
        UUID id = UUID.randomUUID();
        PublicUser user = new PublicUser(uploaderId, "ana", "Ana", null, "avatars/ana.jpg", null, false);
        return new PhotoSummary(id, user, "events/e/photos/" + id + ".jpg", 100, 80, HASH, 2, 1, true, uploadedAt,
                MediaType.PHOTO, null, null);
    }

    static PhotoSummary videoSummary(UUID uploaderId, Instant uploadedAt) {
        UUID id = UUID.randomUUID();
        PublicUser user = new PublicUser(uploaderId, "ana", "Ana", null, "avatars/ana.jpg", null, false);
        return new PhotoSummary(id, user, "events/e/photos/" + id + ".mp4", 720, 1280, HASH, 0, 0, false, uploadedAt,
                MediaType.VIDEO, 12_000, "events/e/photos/" + id + "-poster.jpg");
    }
}
