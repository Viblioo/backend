package com.revibe.backend.application.ports.input.user;

import java.util.UUID;

public interface GetCurrentUserUseCase {

    /** El usuario de la sesión con su perfil. 404 si ya no existe o está borrado. */
    MyProfileView getCurrentUser(UUID userId);
}
