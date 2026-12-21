package com.revibe.backend.application.ports.input.event;

public interface InviteParticipantUseCase {

    InviteParticipantResult invite(InviteParticipantCommand command);
}
