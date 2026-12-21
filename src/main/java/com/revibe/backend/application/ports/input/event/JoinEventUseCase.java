package com.revibe.backend.application.ports.input.event;

public interface JoinEventUseCase {
    JoinEventResult join(JoinEventCommand command);
}
