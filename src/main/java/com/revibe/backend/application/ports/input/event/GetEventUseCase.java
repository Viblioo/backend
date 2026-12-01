package com.revibe.backend.application.ports.input.event;

public interface GetEventUseCase {
    GetEventResult get(GetEventQuery query);
}
