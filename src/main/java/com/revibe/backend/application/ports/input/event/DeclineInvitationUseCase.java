package com.revibe.backend.application.ports.input.event;

public interface DeclineInvitationUseCase {

    DeclineInvitationResult decline(DeclineInvitationCommand command);
}
