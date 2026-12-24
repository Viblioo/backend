package com.revibe.backend.application.service.discovery;

import com.revibe.backend.application.ports.input.user.UserCardView;
import com.revibe.backend.application.ports.output.storage.FileStoragePort;
import com.revibe.backend.application.ports.output.user.PublicUser;
import com.revibe.backend.application.ports.output.user.UserQueryPort;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Nombre y avatar de las personas que acompañan a una sugerencia, en una sola consulta para toda la lista. */
@Component
@RequiredArgsConstructor
class UserCards {

    private final UserQueryPort userQuery;
    private final FileStoragePort fileStorage;

    UserCardView of(PublicUser user) {
        return new UserCardView(user, fileStorage.getUrl(user.avatarKey()));
    }

    Map<UUID, UserCardView> byIds(Collection<UUID> ids) {
        return userQuery.findActiveByIds(ids).stream().collect(Collectors.toMap(PublicUser::id, this::of));
    }

    /** Las de esos ids, en su orden. */
    static List<UserCardView> pick(Map<UUID, UserCardView> cards, List<UUID> ids) {
        return ids.stream().map(cards::get).filter(Objects::nonNull).toList();
    }
}
