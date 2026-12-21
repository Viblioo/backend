package com.revibe.backend.application.service.event;

import com.revibe.backend.application.ports.input.event.UpdateEventCommand;
import com.revibe.backend.application.ports.input.event.UpdateEventResult;
import com.revibe.backend.application.ports.input.event.UpdateEventUseCase;
import com.revibe.backend.application.ports.output.event.EventParticipantRepositoryPort;
import com.revibe.backend.application.ports.output.event.EventRepositoryPort;
import com.revibe.backend.application.ports.output.expense.ExpenseRepositoryPort;
import com.revibe.backend.application.ports.output.outbox.GraphOutboxPort;
import com.revibe.backend.application.ports.output.storage.FileStoragePort;
import com.revibe.backend.domain.exception.EventNotEditableException;
import com.revibe.backend.domain.exception.EventNotFoundException;
import com.revibe.backend.domain.exception.InvalidEventDataException;
import com.revibe.backend.domain.exception.NotEventOrganizerException;
import com.revibe.backend.domain.model.Event;
import com.revibe.backend.domain.model.EventParticipant;
import com.revibe.backend.domain.model.EventStatus;
import com.revibe.backend.domain.model.EventVisibility;
import com.revibe.backend.domain.model.OutboxEvent;
import com.revibe.backend.domain.model.OutboxEventType;
import com.revibe.backend.domain.model.StorageKeys;
import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class UpdateEventService implements UpdateEventUseCase {

    private final EventRepositoryPort eventRepository;
    private final EventParticipantRepositoryPort participantRepository;
    private final GraphOutboxPort outboxRepository;
    private final FileStoragePort fileStorage;
    private final ExpenseRepositoryPort expenseRepository;
    private final Clock clock;

    @Override
    @Transactional
    public UpdateEventResult update(UpdateEventCommand command) {

        var event = eventRepository.findById(command.eventId()).orElseThrow(EventNotFoundException::new);
        var now = Instant.now(clock);
        ensureCanEdit(event, command, now);
        validateFields(command, now);
        ensureAlbumTimesCanChange(event, command, now);
        ensureCurrencyCanChange(event, command);

        // Si algo falla después de esto, la transacción hace rollback y no se guarda nada
        event.update(
                strip(command.title()),
                command.description(),
                strip(command.placeName()),
                command.lat(),
                command.lon(),
                command.startsAt(),
                command.endsAt(),
                command.visibility(),
                command.maxParticipants(),
                command.coverKey(),
                command.currency(),
                command.categoryId());

        validateMerged(event);

        var saved = eventRepository.save(event);

        // Misma transacción que el UPDATE: o se guardan los dos o ninguno
        String payload = "{\"eventId\":\"%s\",\"ownerId\":\"%s\",\"categoryId\":%d,\"visibility\":\"%s\",\"startsAt\":\"%s\",\"lat\":%s,\"lon\":%s}"
                .formatted(saved.getId(), saved.getOwnerId(), saved.getCategoryId(),
                        saved.getVisibility().name().toLowerCase(Locale.ROOT), saved.getStartsAt(),
                        saved.getLat(), saved.getLon());

        outboxRepository.save(OutboxEvent.pending(OutboxEventType.EVENT_UPDATED, payload));
        var coverUrl = fileStorage.getUrl(saved.getCoverKey());

        log.info("Evento {} actualizado por {}", saved.getId(), command.userId());
        return new UpdateEventResult(saved, coverUrl);
    }

    /** Editan el owner y los admins. A los demás, si el evento no es público, 404 para no revelar que existe. */
    private void ensureCanEdit(Event event, UpdateEventCommand command, Instant now) {
        if (!canEdit(event, command.userId())) {
            if (event.getVisibility() != EventVisibility.PUBLIC) {
                throw new EventNotFoundException();
            }
            throw new NotEventOrganizerException();
        }
        if (event.getStatus() == EventStatus.CANCELLED) {
            throw EventNotEditableException.cancelled();
        }
        if (!event.getEndsAt().isAfter(now)) {
            throw EventNotEditableException.finished();
        }
    }

    private boolean canEdit(Event event, UUID userId) {
        return event.getOwnerId().equals(userId)
                || participantRepository.findByEventAndUser(event.getId(), userId)
                        .filter(EventParticipant::isAccepted)
                        .filter(EventParticipant::isOrganizer)
                        .isPresent();
    }

    /**
     * El álbum secreto se abre en startsAt y se revela en endsAt. Una vez empezado el plan, mover el inicio cerraría un
     * álbum con fotos ya subidas, y poner el fin en el pasado lo revelaría de golpe.
     */
    private void ensureAlbumTimesCanChange(Event event, UpdateEventCommand command, Instant now) {
        boolean started = !now.isBefore(event.getStartsAt());
        if (started && command.startsAt() != null && !command.startsAt().equals(event.getStartsAt())) {
            throw new InvalidEventDataException("startsAt", "El plan ya ha empezado: no se puede cambiar el inicio");
        }
        if (command.endsAt() != null && !command.endsAt().isAfter(now)) {
            throw new InvalidEventDataException("endsAt", "La fecha de fin tiene que ser futura");
        }
    }

    /** Los gastos del Tricount están en la moneda del evento: con gastos ya no se puede cambiar. */
    private void ensureCurrencyCanChange(Event event, UpdateEventCommand command) {
        if (command.currency() != null && !command.currency().equals(event.getCurrency())
                && expenseRepository.existsActiveByEvent(event.getId())) {
            throw new InvalidEventDataException("currency", "No se puede cambiar la moneda de un plan con gastos");
        }
    }

    /** Lo que se puede comprobar solo con lo que llega en la petición. */
    private void validateFields(UpdateEventCommand command, Instant now) {
        if (command.title() != null && command.title().isBlank()) {
            throw new InvalidEventDataException("title", "El título no puede estar vacío");
        }
        if (command.placeName() != null && command.placeName().isBlank()) {
            throw new InvalidEventDataException("placeName", "El lugar no puede estar vacío");
        }
        if ((command.lat() == null) != (command.lon() == null)) {
            throw new InvalidEventDataException("lat", "lat y lon tienen que venir juntos");
        }
        if (!StorageKeys.isAllowedClientKey(command.coverKey())) {
            throw new InvalidEventDataException("coverKey", "Portada no válida");
        }
        if (command.startsAt() != null && command.startsAt().isBefore(now)) {
            throw new InvalidEventDataException("startsAt", "El evento no puede empezar en el pasado");
        }
    }

    /** Lo que depende del evento ya mezclado (valores nuevos + los que no cambian). */
    private void validateMerged(Event event) {
        if (!event.getEndsAt().isAfter(event.getStartsAt())) {
            throw new InvalidEventDataException("endsAt", "La fecha de fin debe ser posterior a la de inicio");
        }
        if (event.getMaxParticipants() != null) {
            if (event.getMaxParticipants() < 2) {
                throw new InvalidEventDataException("maxParticipants", "Debe ser al menos 2");
            }
            long accepted = participantRepository.countAccepted(event.getId());
            if (event.getMaxParticipants() < accepted) {
                throw new InvalidEventDataException("maxParticipants",
                        "Ya hay %d participantes, no puede ser menor".formatted(accepted));
            }
        }
    }

    private static String strip(String value) {
        return value == null ? null : value.strip();
    }
}
