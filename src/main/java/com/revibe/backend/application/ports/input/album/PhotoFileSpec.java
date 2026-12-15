package com.revibe.backend.application.ports.input.album;

/** Una foto que la app quiere subir: lo que declara antes de tener la URL. */
public record PhotoFileSpec(String contentType, long sizeBytes) {
}
