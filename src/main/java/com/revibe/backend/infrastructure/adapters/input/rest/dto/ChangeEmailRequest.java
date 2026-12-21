package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Body de POST /users/me/email. */
public record ChangeEmailRequest(
        @NotBlank @Email @Size(max = 254)
        String newEmail,
        @NotBlank @Size(max = 200)
        String password) {

    @Override
    public String toString() {
        return "ChangeEmailRequest[newEmail=%s]".formatted(newEmail);
    }
}
