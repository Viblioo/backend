package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** La key que devolvió POST /users/me/avatar/upload, una vez subido el fichero. */
public record SetAvatarRequest(@NotBlank @Size(max = 200)
String key) {
}
