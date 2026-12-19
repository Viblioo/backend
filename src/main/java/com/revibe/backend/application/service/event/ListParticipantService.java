package com.revibe.backend.application.service.event;

import com.revibe.backend.application.ports.input.event.GetEventQuery;
import com.revibe.backend.application.ports.input.event.GetEventUseCase;
import com.revibe.backend.application.ports.input.event.ListParticipantQuery;
import com.revibe.backend.application.ports.input.event.ListParticipantUseCase;
import com.revibe.backend.application.ports.input.event.ParticipantView;
import com.revibe.backend.application.ports.output.event.ParticipantQueryPort;
import com.revibe.backend.application.ports.output.event.ParticipantSummary;
import com.revibe.backend.application.ports.output.storage.FileStoragePort;
import com.revibe.backend.domain.exception.EventAccessDeniedException;
import com.revibe.backend.domain.model.EventParticipant;
import com.revibe.backend.domain.model.ParticipantStatus;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Quién va a un evento (pestaña Participantes).
 * <ul>
 * <li>ACCEPTED: las mismas reglas que ver el evento (GET /events/{id}); si no puede verlo, 404.</li>
 * <li>INVITED: solo participantes aceptados.</li>
 * <li>REQUESTED: solo organizadores.</li>
 * </ul>
 * lastReadMessageId (el "visto" del chat) solo se devuelve a participantes aceptados.
 */
@Service
@RequiredArgsConstructor
public class ListParticipantService implements ListParticipantUseCase {

    private final GetEventUseCase getEventUseCase;
    private final EventMemberAccess memberAccess;
    private final ParticipantQueryPort participantQuery;
    private final FileStoragePort fileStorage;

    @Override
    @Transactional(readOnly = true)
    public List<ParticipantView> list(ListParticipantQuery query) {
        ParticipantStatus status = query.status();
        boolean viewerIsMember = switch (status) {
            case ACCEPTED -> {
                // Lanza EventNotFoundException (404) si no puede ver el evento, igual que GET /events/{id}
                var event = getEventUseCase.get(new GetEventQuery(query.eventId(), query.viewerId()));
                yield event.viewerStatus() == ParticipantStatus.ACCEPTED;
            }
            case INVITED -> {
                memberAccess.requireAccepted(query.eventId(), query.viewerId());
                yield true;
            }
            case REQUESTED -> {
                EventParticipant viewer = memberAccess.requireAccepted(query.eventId(), query.viewerId());
                if (!viewer.isOrganizer()) {
                    throw new EventAccessDeniedException();
                }
                yield true;
            }
            // El controller ya lo filtra: esto es por si alguien llama al servicio desde otro sitio
            case DECLINED, LEFT, REMOVED -> throw new IllegalArgumentException(
                    "Solo se pueden listar participantes accepted, invited o requested");
        };

        return participantQuery.findByEvent(query.eventId(), status, query.viewerId())
                .stream()
                .map(summary -> toView(summary, viewerIsMember))
                .toList();
    }

    private ParticipantView toView(ParticipantSummary summary, boolean viewerIsMember) {
        return new ParticipantView(summary.userId(), summary.username(), summary.firstName(), summary.lastName(),
                fileStorage.getUrl(summary.avatarKey()), summary.role(), summary.status(), summary.invitedBy(),
                summary.joinedAt(), viewerIsMember ? summary.lastReadMessageId() : null);
    }
}
