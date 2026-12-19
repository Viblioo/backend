package com.revibe.backend.application.ports.output.auth;

public interface EmailSenderPort {

    void sendActivation(String to, String code);

    void sendPasswordReset(String to, String code);

    /** Código para confirmar que {@code to} es el email nuevo de la cuenta. */
    void sendEmailChangeCode(String to, String code);

    /** Aviso a la dirección antigua de que el email de la cuenta ha cambiado. */
    void sendEmailChanged(String to, String newEmail);
}
