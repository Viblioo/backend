package com.revibe.backend.application.ports.input.event;

import java.util.List;

public interface ListParticipantUseCase {
    List<ParticipantView> list(ListParticipantQuery query);
}
