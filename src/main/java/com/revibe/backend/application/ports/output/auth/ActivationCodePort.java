package com.revibe.backend.application.ports.output.auth;

import java.util.Optional;
import java.util.UUID;

/**
 * Códigos de activación de cuenta con caducidad.
 */
public interface ActivationCodePort {

    /** Genera un código nuevo para el usuario y lo devuelve en claro (solo se guarda su hash). */
    String create(UUID userId);

    /**
     * Devuelve el usuario del código, o vacío si no existe o ha caducado. No lo invalida: los escáneres de los clientes
     * de correo abren el enlace antes que el usuario, y su clic tiene que seguir funcionando.
     */
    Optional<UUID> find(String code);
}
