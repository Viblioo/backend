package com.revibe.backend.application.ports.input.event;

import java.util.List;

public interface ListEventsUseCase {

    List<EventListItemView> list(ListEventsQuery query);
}
