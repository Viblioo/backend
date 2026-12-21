package com.revibe.backend.domain.exception;

/** No se puede cambiar el rol de este participante. Una factoría por cada motivo. */
public class RoleChangeNotAllowedException extends RuntimeException {

    private RoleChangeNotAllowedException(String message) {
        super(message);
    }

    public static RoleChangeNotAllowedException notOrganizer() {
        return new RoleChangeNotAllowedException("Solo el creador del evento o un admin puede hacer admin a alguien");
    }

    public static RoleChangeNotAllowedException onlyOwnerDemotes() {
        return new RoleChangeNotAllowedException("Solo el creador del evento puede quitar el rol de admin");
    }

    public static RoleChangeNotAllowedException owner() {
        return new RoleChangeNotAllowedException("No se puede cambiar el rol del creador del evento");
    }
}
