package com.revibe.backend.application.service.settlement;

import com.revibe.backend.application.ports.input.settlement.CreateSettlementCommand;
import com.revibe.backend.application.ports.input.settlement.CreateSettlementResult;
import com.revibe.backend.application.ports.input.settlement.CreateSettlementUseCase;
import com.revibe.backend.application.ports.output.event.EventParticipantRepositoryPort;
import com.revibe.backend.application.ports.output.expense.SettlementRepositoryPort;
import com.revibe.backend.application.service.chat.ExpenseChatNotifier;
import com.revibe.backend.application.service.event.EventMember;
import com.revibe.backend.application.service.event.EventMemberAccess;
import com.revibe.backend.domain.exception.ClientRequestIdConflictException;
import com.revibe.backend.domain.exception.InvalidSettlementException;
import com.revibe.backend.domain.model.Settlement;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Registrar un pago entre dos personas del plan. Se puede también en un plan cancelado: las deudas siguen. */
@Slf4j
@Service
@RequiredArgsConstructor
public class CreateSettlementService implements CreateSettlementUseCase {

    private final EventMemberAccess access;
    private final EventParticipantRepositoryPort participantRepository;
    private final SettlementRepositoryPort settlementRepository;
    private final ExpenseChatNotifier chatNotifier;
    private final Clock clock;

    @Override
    @Transactional
    public CreateSettlementResult create(CreateSettlementCommand command) {
        EventMember member = access.requireAcceptedMember(command.eventId(), command.actorId());
        String currency = member.event().getCurrency();

        Optional<Settlement> previous = settlementRepository.findByClientRequestId(command.clientRequestId());
        if (previous.isPresent()) {
            Settlement existing = previous.get();
            boolean mine = command.actorId().equals(existing.getFromUserId())
                    || command.actorId().equals(existing.getToUserId());
            if (!existing.getEventId().equals(command.eventId()) || !mine) {
                throw new ClientRequestIdConflictException();
            }
            return new CreateSettlementResult(existing, currency, false);
        }

        // register comprueba que el actor es uno de los dos; aquí, que el otro es o fue del plan
        Settlement settlement = Settlement.register(command.eventId(), command.actorId(), command.fromUserId(),
                command.toUserId(), command.amountCents(), command.clientRequestId(), Instant.now(clock));
        boolean actorPays = command.actorId().equals(command.fromUserId());
        UUID other = actorPays ? command.toUserId() : command.fromUserId();
        if (!participantRepository.hasBeenMember(command.eventId(), other)) {
            throw new InvalidSettlementException(actorPays ? "toUserId" : "fromUserId",
                    "Esa persona no ha participado en el plan");
        }

        Settlement saved = settlementRepository.save(settlement);
        if (!saved.isPending()) {
            chatNotifier.settlementConfirmed(saved, currency);
        }
        log.info("Pago {} registrado en el evento {} por {} ({} -> {}, {} céntimos, {})", saved.getId(),
                saved.getEventId(), command.actorId(), saved.getFromUserId(), saved.getToUserId(),
                saved.getAmountCents(), saved.isPending() ? "pendiente" : "confirmado");
        return new CreateSettlementResult(saved, currency, true);
    }
}
