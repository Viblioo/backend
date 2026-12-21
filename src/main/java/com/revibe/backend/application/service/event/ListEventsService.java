package com.revibe.backend.application.service.event;

import com.revibe.backend.application.ports.input.event.EventListItemView;
import com.revibe.backend.application.ports.input.event.ListEventsQuery;
import com.revibe.backend.application.ports.input.event.ListEventsUseCase;
import com.revibe.backend.application.ports.output.event.EventListItem;
import com.revibe.backend.application.ports.output.event.EventQueryPort;
import com.revibe.backend.application.ports.output.storage.FileStoragePort;
import com.revibe.backend.domain.exception.InvalidEventDataException;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Lista de planes del mapa. Las reglas de qué se ve están en la consulta (EventQueryPort). */
@Service
@RequiredArgsConstructor
public class ListEventsService implements ListEventsUseCase {

    static final int DEFAULT_LIMIT = 50;
    static final int MAX_LIMIT = 100;

    private final EventQueryPort eventQuery;
    private final FileStoragePort fileStorage;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true)
    public List<EventListItemView> list(ListEventsQuery query) {
        int limit = query.limit() != null ? query.limit() : DEFAULT_LIMIT;
        if (limit < 1 || limit > MAX_LIMIT) {
            throw new InvalidEventDataException("limit", "El límite debe estar entre 1 y " + MAX_LIMIT);
        }

        return eventQuery.findVisibleForMap(query.viewerId(), Instant.now(clock), limit)
                .stream()
                .map(this::toView)
                .toList();
    }

    private EventListItemView toView(EventListItem item) {
        return new EventListItemView(item.event(), fileStorage.getUrl(item.event().getCoverKey()),
                item.participantCount(), item.myStatus());
    }
}
