package com.revibe.backend.application.ports.output.storage;

import org.springframework.lang.Nullable;

/** Lo que el almacén dice de un fichero ya subido (HEAD). */
public record StoredObject(long sizeBytes, @Nullable
String contentType) {
}
