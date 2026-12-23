package com.revibe.backend.domain.model;

import java.util.Locale;

/** Qué es un elemento del álbum. En la BD va en minúsculas (photo.media_type). */
public enum MediaType {

    PHOTO,

    /** Vídeo corto con sonido. Lleva duración y una portada (poster) que sube la app. */
    VIDEO;

    public String dbValue() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static MediaType fromDb(String value) {
        return valueOf(value.toUpperCase(Locale.ROOT));
    }
}
