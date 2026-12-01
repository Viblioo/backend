package com.revibe.backend.application.ports.input.event;

public interface LeaveEventUseCase {
    LeaveEventResult leave(LeaveEventCommand command);
}
