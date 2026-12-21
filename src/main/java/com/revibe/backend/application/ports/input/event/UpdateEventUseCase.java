package com.revibe.backend.application.ports.input.event;

public interface UpdateEventUseCase {
    UpdateEventResult update(UpdateEventCommand command);
}
