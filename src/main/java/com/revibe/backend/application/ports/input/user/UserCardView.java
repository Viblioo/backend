package com.revibe.backend.application.ports.input.user;

import com.revibe.backend.application.ports.output.user.PublicUser;
import org.springframework.lang.Nullable;

/** Un usuario en una lista (búsqueda): lo justo para pintar nombre y avatar. */
public record UserCardView(PublicUser user, @Nullable
String avatarUrl) {
}
