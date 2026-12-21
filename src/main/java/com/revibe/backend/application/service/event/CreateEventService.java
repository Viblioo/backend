package com.revibe.backend.application.service.event;

import com.revibe.backend.application.ports.input.event.CreateEventCommand;
import com.revibe.backend.application.ports.input.event.CreateEventResult;
import com.revibe.backend.application.ports.input.event.CreateEventUseCase;
import com.revibe.backend.application.ports.output.album.AlbumRepositoryPort;
import com.revibe.backend.application.ports.output.event.EventParticipantRepositoryPort;
import com.revibe.backend.application.ports.output.event.EventRepositoryPort;
import com.revibe.backend.application.ports.output.outbox.GraphOutboxPort;
import com.revibe.backend.application.ports.output.storage.FileStoragePort;
import com.revibe.backend.domain.exception.InvalidEventDataException;
import com.revibe.backend.domain.model.*;
import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class CreateEventService implements CreateEventUseCase {

    /** Visibilidad si el usuario no elige ninguna. */
    private static final EventVisibility DEFAULT_VISIBILITY = EventVisibility.PRIVATE;

    /** Moneda si el request no trae ninguna (event.currency es NOT NULL). */
    private static final String DEFAULT_CURRENCY = "EUR";

    private final EventRepositoryPort eventRepository;
    private final EventParticipantRepositoryPort participantRepository;
    private final GraphOutboxPort outboxRepository;
    private final FileStoragePort fileStorage;
    private final AlbumRepositoryPort albumRepository;
    private final Clock clock;

    @Override
    @Transactional
    public CreateEventResult create(CreateEventCommand command) {

        if (command.startsAt().isBefore(Instant.now(clock))) {
            throw new InvalidEventDataException("startsAt", "El evento no puede empezar en el pasado");
        }

        if (command.endsAt() == null) {
            throw new InvalidEventDataException("endsAt", "La fecha de fin es obligatoria");
        }

        if (!command.endsAt().isAfter(command.startsAt())) {
            throw new InvalidEventDataException("endsAt", "La fecha de fin debe ser posterior a la de inicio");
        }

        if (!StorageKeys.isAllowedClientKey(command.coverKey())) {
            throw new InvalidEventDataException("coverKey", "Portada no válida");
        }

        if (command.maxParticipants() != null && command.maxParticipants() < 2) {
            throw new InvalidEventDataException("maxParticipants", "Debe ser al menos 2");
        }

        var event = new Event(
                null, // id: lo genera Hibernate
                command.ownerId(),
                command.title().strip(),
                blankToNull(command.description()),
                command.categoryId(),
                blankToNull(command.placeName()),
                command.lat(),
                command.lon(),
                command.startsAt(),
                command.endsAt(),
                command.visibility() != null ? command.visibility() : DEFAULT_VISIBILITY,
                command.maxParticipants(),
                blankToNull(command.coverKey()),
                command.currency() != null ? command.currency() : DEFAULT_CURRENCY, // formato validado en el request
                EventStatus.ACTIVE, // siempre nace activo
                null, // createdAt: @CreationTimestamp
                null); // updatedAt: @UpdateTimestamp

        var saved = eventRepository.save(event);

        // El creador es participante con rol owner desde el principio (misma transacción)
        participantRepository.save(EventParticipant.owner(saved.getId(), saved.getOwnerId()));

        // Cada plan tiene su álbum secreto desde que se crea
        albumRepository.save(Album.forEvent(saved.getId(), Instant.now(clock)));

        // Misma transacción que el INSERT del evento: o se guardan los dos o ninguno
        String payload = "{\"eventId\":\"%s\",\"ownerId\":\"%s\",\"categoryId\":%d,\"visibility\":\"%s\",\"startsAt\":\"%s\",\"lat\":%s,\"lon\":%s}"
                .formatted(saved.getId(), saved.getOwnerId(), saved.getCategoryId(),
                        saved.getVisibility().name().toLowerCase(Locale.ROOT), saved.getStartsAt(),
                        saved.getLat(), saved.getLon());

        outboxRepository.save(OutboxEvent.pending(OutboxEventType.EVENT_CREATED, payload));
        var coverUrl = fileStorage.getUrl(saved.getCoverKey());

        log.info("Evento {} creado por {} ({})", saved.getId(), saved.getOwnerId(), saved.getVisibility());
        return new CreateEventResult(saved, coverUrl);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
