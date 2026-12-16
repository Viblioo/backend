package com.revibe.backend.application.ports.input.user;

public interface UpdateProfileUseCase {

    /**
     * Cambia nombre, apellidos, bio y/o username.
     *
     * @throws com.revibe.backend.domain.exception.InvalidUserDataException
     *             algún campo no cumple las reglas (400)
     * @throws com.revibe.backend.domain.exception.UserAlreadyExistsException
     *             el username ya es de otro (409)
     * @throws com.revibe.backend.domain.exception.UsernameChangeTooSoonException
     *             cambió el username hace menos de 14 días (409)
     */
    MyProfileView update(UpdateProfileCommand command);
}
