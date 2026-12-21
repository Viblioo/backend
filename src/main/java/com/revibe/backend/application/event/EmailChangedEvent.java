package com.revibe.backend.application.event;

/** El email de la cuenta ha cambiado: se avisa a la dirección antigua por si no lo ha hecho su dueño. */
public record EmailChangedEvent(String oldEmail, String newEmail) {
}
