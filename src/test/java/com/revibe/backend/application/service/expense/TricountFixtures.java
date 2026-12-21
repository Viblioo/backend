package com.revibe.backend.application.service.expense;

import com.revibe.backend.application.service.event.EventMember;
import com.revibe.backend.domain.model.Event;
import com.revibe.backend.domain.model.EventParticipant;
import com.revibe.backend.domain.model.EventStatus;
import com.revibe.backend.domain.model.EventVisibility;
import com.revibe.backend.domain.model.Expense;
import com.revibe.backend.domain.model.ExpenseShare;
import com.revibe.backend.domain.model.ParticipantRole;
import com.revibe.backend.domain.model.ParticipantStatus;
import com.revibe.backend.domain.model.SplitType;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Datos de prueba comunes de los tests del Tricount. */
public final class TricountFixtures {

    public static final Instant NOW = Instant.parse("2026-12-04T18:00:00Z");
    public static final LocalDate TODAY = LocalDate.of(2026, 12, 4);

    private TricountFixtures() {
    }

    public static EventMember member(UUID eventId, UUID userId, ParticipantRole role, EventStatus status) {
        Event event = new Event(eventId, UUID.randomUUID(), "Rooftop", null, (short) 1, null, null, null,
                NOW.plusSeconds(3600), NOW.plusSeconds(4 * 3600), EventVisibility.PUBLIC, null, null, "EUR", status,
                NOW, NOW);
        EventParticipant me = new EventParticipant(eventId, userId, role, ParticipantStatus.ACCEPTED, null, null, null,
                NOW, NOW);
        return new EventMember(event, me);
    }

    public static EventMember member(UUID eventId, UUID userId) {
        return member(eventId, userId, ParticipantRole.MEMBER, EventStatus.ACTIVE);
    }

    /** Un gasto ya guardado (con id) de 30,00 pagado por payer entre los dos. */
    public static Expense savedExpense(UUID eventId, UUID payer, UUID createdBy, UUID other) {
        return new Expense(UUID.randomUUID(), eventId, payer, createdBy, "Cena", 3000, SplitType.EQUAL, TODAY,
                UUID.randomUUID(), NOW, NOW, null,
                List.of(new ExpenseShare(payer, 1500), new ExpenseShare(other, 1500)));
    }
}
