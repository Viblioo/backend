package com.revibe.backend.application.service.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.revibe.backend.application.ports.input.event.ListEventsQuery;
import com.revibe.backend.application.ports.output.event.EventListItem;
import com.revibe.backend.application.ports.output.event.EventQueryPort;
import com.revibe.backend.application.ports.output.storage.FileStoragePort;
import com.revibe.backend.domain.exception.InvalidEventDataException;
import com.revibe.backend.domain.model.Event;
import com.revibe.backend.domain.model.EventStatus;
import com.revibe.backend.domain.model.EventVisibility;
import com.revibe.backend.domain.model.ParticipantStatus;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ListEventsServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-03T10:00:00Z");

    private final UUID viewerId = UUID.randomUUID();

    @Mock
    private EventQueryPort eventQuery;
    @Mock
    private FileStoragePort fileStorage;

    private ListEventsService service;

    @BeforeEach
    void setUp() {
        service = new ListEventsService(eventQuery, fileStorage, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void usesTheDefaultLimitAndTheClockWhenNoLimitIsGiven() {
        when(eventQuery.findVisibleForMap(viewerId, NOW, ListEventsService.DEFAULT_LIMIT)).thenReturn(List.of());

        assertThat(service.list(new ListEventsQuery(viewerId, null))).isEmpty();

        verify(eventQuery).findVisibleForMap(viewerId, NOW, 50);
    }

    @Test
    void mapsEachEventWithItsCoverUrlCountAndMyStatus() {
        Event event = event("covers/plan.jpg");
        when(eventQuery.findVisibleForMap(viewerId, NOW, 10))
                .thenReturn(List.of(new EventListItem(event, 7, ParticipantStatus.INVITED)));
        when(fileStorage.getUrl("covers/plan.jpg")).thenReturn("https://cdn.revibe.test/covers/plan.jpg");

        var items = service.list(new ListEventsQuery(viewerId, 10));

        assertThat(items).singleElement().satisfies(item -> {
            assertThat(item.event()).isSameAs(event);
            assertThat(item.coverUrl()).isEqualTo("https://cdn.revibe.test/covers/plan.jpg");
            assertThat(item.participantCount()).isEqualTo(7);
            assertThat(item.myStatus()).isEqualTo(ParticipantStatus.INVITED);
        });
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1, 101})
    void rejectsALimitOutOfRange(int limit) {
        assertThatThrownBy(() -> service.list(new ListEventsQuery(viewerId, limit)))
                .isInstanceOf(InvalidEventDataException.class);
        verifyNoInteractions(eventQuery);
    }

    @Test
    void acceptsTheMaximumLimit() {
        when(eventQuery.findVisibleForMap(viewerId, NOW, 100)).thenReturn(List.of());

        assertThat(service.list(new ListEventsQuery(viewerId, 100))).isEmpty();
    }

    private Event event(String coverKey) {
        return new Event(UUID.randomUUID(), UUID.randomUUID(), "Rooftop", null, (short) 1, "Gran Vía", null, null,
                NOW.plusSeconds(3600), NOW.plusSeconds(4 * 3600), EventVisibility.PUBLIC, null, coverKey, "EUR",
                EventStatus.ACTIVE, NOW,
                NOW);
    }
}
