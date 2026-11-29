package com.revibe.backend.application.ports.input;

public interface ChangeVisibilityUseCase {

    /** Cambia si el perfil del usuario es privado. UserNotFoundException si el usuario ya no existe. */
    void changeVisibility(ChangeVisibilityCommand command);
}
