package com.revibe.backend.domain.model;

/** Estados de photo.status (V5). En la BD van en minúsculas. */
public enum PhotoStatus {

    /** URL de subida entregada; la app aún no ha confirmado (en la BD 'processing'). */
    PROCESSING,

    /** Confirmada y comprobada: sale en la galería. */
    READY,

    /** Lo subido no coincide con lo pedido (tamaño, tipo); el objeto se borra. */
    REJECTED,

    /** Borrada por quien la subió o por un organizador. */
    DELETED;

    public String dbValue() {
        return name().toLowerCase();
    }

    public static PhotoStatus fromDb(String value) {
        return valueOf(value.toUpperCase());
    }
}
