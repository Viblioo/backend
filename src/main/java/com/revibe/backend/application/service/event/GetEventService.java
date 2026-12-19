package com.revibe.backend.application.service.event;

import com.revibe.backend.application.ports.input.event.GetEventQuery;
import com.revibe.backend.application.ports.input.event.GetEventResult;
import com.revibe.backend.application.ports.input.event.GetEventUseCase;
import com.revibe.backend.application.ports.output.event.EventParticipantRepositoryPort;
import com.revibe.backend.application.ports.output.event.EventRepositoryPort;
import com.revibe.backend.application.ports.output.social.SocialGraphPort;
import com.revibe.backend.application.ports.output.storage.FileStoragePort;
import com.revibe.backend.domain.exception.EventNotFoundException;
import com.revibe.backend.domain.model.Event;
import com.revibe.backend.domain.model.EventParticipant;
import com.revibe.backend.domain.model.ParticipantStatus;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class GetEventService implements GetEventUseCase {

    private final EventRepositoryPort eventRepository;
    private final EventParticipantRepositoryPort participantRepository;
    private final SocialGraphPort socialGraph;
    private final FileStoragePort fileStorage;

    @Override
    @Transactional(readOnly = true)
    public GetEventResult get(GetEventQuery query) {
        var event = eventRepository.findById(query.eventId()).orElseThrow(EventNotFoundException::new);

        // La fila del que mira se lee una sola vez: sirve para la visibilidad y para su rol/estado en la cabecera
        Optional<EventParticipant> viewer = participantRepository.findByEventAndUser(event.getId(), query.userId());

        ensureVisibleTo(event, query.userId(), viewer);
        var coverUrl = fileStorage.getUrl(event.getCoverKey());
        long acceptedCount = participantRepository.countByStatus(event.getId(), ParticipantStatus.ACCEPTED);
        long invitedCount = participantRepository.countByStatus(event.getId(), ParticipantStatus.INVITED);

        return new GetEventResult(event, coverUrl, acceptedCount, invitedCount,
                viewer.map(EventParticipant::getRole).orElse(null),
                viewer.map(EventParticipant::getStatus).orElse(null));
    }

    /**
     * Quien no puede verlo recibe 404, igual que si no existiera (no revelamos que existe).
     * <ul>
     * <li>El owner siempre lo ve.</li>
     * <li>Bloqueo con el owner en cualquier sentido: nadie más lo ve, sea cual sea la visibilidad.</li>
     * <li>PUBLIC: cualquiera.</li>
     * <li>FRIENDS: amigos del owner o quien ya tiene relación con el evento (invitado, participante...), salvo expulsados.</li>
     * <li>PRIVATE: solo quien tiene relación con el evento, como en join.</li>
     * </ul>
     * Los eventos cancelados se siguen viendo: el status de la respuesta dice que están cancelados.
     */
    private void ensureVisibleTo(Event event, UUID userId, Optional<EventParticipant> viewer) {
        if (event.getOwnerId().equals(userId)) {
            return;
        }
        if (socialGraph.isBlockedEitherWay(event.getOwnerId(), userId)) {
            throw new EventNotFoundException();
        }
        // Tiene fila en event_participant, con el estado que sea (invited, accepted, left...) menos expulsado
        boolean hasRelation = viewer.isPresent() && !viewer.get().isRemoved();
        boolean visible = switch (event.getVisibility()) {
            case PUBLIC -> true;
            case FRIENDS -> socialGraph.areFriends(event.getOwnerId(), userId) || hasRelation;
            case PRIVATE -> hasRelation;
        };
        if (!visible) {
            throw new EventNotFoundException();
        }
    }
}
