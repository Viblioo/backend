package com.revibe.backend.application.ports.input.post;

public interface GetFeedUseCase {

    /** Las publicaciones propias y de quien sigue el usuario, de la más reciente a la más antigua. */
    FeedPage get(GetFeedQuery query);
}
