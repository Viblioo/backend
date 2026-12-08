package com.revibe.backend.application.service.album;

import com.revibe.backend.application.ports.output.album.PhotoSummary;
import com.revibe.backend.application.ports.output.user.PublicUser;
import com.revibe.backend.application.service.event.EventMember;
import com.revibe.backend.domain.model.Album;
import com.revibe.backend.domain.model.Event;
import com.revibe.backend.domain.model.EventParticipant;
import com.revibe.backend.domain.model.EventStatus;
import com.revibe.backend.domain.model.EventVisibility;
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
        return new AlbumSettings("image/jpeg, image/png,image/webp,image/heic", 15 * 1024 * 1024, 20, 1000, 10, 60, 30,
                100, 200);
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
                ready ? createdAt : null);
    }

    static PhotoSummary summary(UUID uploaderId, Instant uploadedAt) {
        UUID id = UUID.randomUUID();
        PublicUser user = new PublicUser(uploaderId, "ana", "Ana", null, "avatars/ana.jpg", null, false);
        return new PhotoSummary(id, user, "events/e/photos/" + id + ".jpg", 100, 80, HASH, 2, 1, true, uploadedAt);
    }
}
