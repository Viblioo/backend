package com.revibe.backend.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.revibe.backend.domain.exception.AlbumNotOpenException;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AlbumTest {

    private static final Instant STARTS = Instant.parse("2026-12-12T20:00:00Z");
    private static final Instant ENDS = Instant.parse("2026-12-13T02:00:00Z");

    @Test
    void phaseFollowsEventTimes() {
        assertThat(AlbumPhase.at(STARTS, ENDS, STARTS.minusSeconds(1))).isEqualTo(AlbumPhase.NOT_STARTED);
        assertThat(AlbumPhase.at(STARTS, ENDS, STARTS)).isEqualTo(AlbumPhase.OPEN);
        assertThat(AlbumPhase.at(STARTS, ENDS, ENDS.minusSeconds(1))).isEqualTo(AlbumPhase.OPEN);
        assertThat(AlbumPhase.at(STARTS, ENDS, ENDS)).isEqualTo(AlbumPhase.REVEALED);
    }

    @Test
    void uploadsOnlyWhileOpen() {
        Event event = event(EventStatus.ACTIVE);

        assertThatCode(() -> Album.checkCanUpload(event, STARTS)).doesNotThrowAnyException();
        assertThatThrownBy(() -> Album.checkCanUpload(event, STARTS.minusSeconds(1)))
                .isInstanceOf(AlbumNotOpenException.class)
                .hasMessageContaining("empieza");
        assertThatThrownBy(() -> Album.checkCanUpload(event, ENDS))
                .isInstanceOf(AlbumNotOpenException.class)
                .hasMessageContaining("terminado");
    }

    @Test
    void cancelledEventDoesNotAcceptUploads() {
        assertThatThrownBy(() -> Album.checkCanUpload(event(EventStatus.CANCELLED), STARTS.plusSeconds(60)))
                .isInstanceOf(AlbumNotOpenException.class)
                .hasMessageContaining("cancelado");
    }

    @Test
    void forEventHasNoIdUntilSaved() {
        UUID eventId = UUID.randomUUID();
        Album album = Album.forEvent(eventId, STARTS);

        assertThat(album.getId()).isNull();
        assertThat(album.getEventId()).isEqualTo(eventId);
    }

    private static Event event(EventStatus status) {
        return new Event(UUID.randomUUID(), UUID.randomUUID(), "Cena", null, (short) 1, null, null, null, STARTS, ENDS,
                EventVisibility.PRIVATE, null, null, "EUR", status, null, null);
    }
}
