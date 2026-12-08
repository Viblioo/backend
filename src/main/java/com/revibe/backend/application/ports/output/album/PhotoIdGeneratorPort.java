package com.revibe.backend.application.ports.output.album;

import java.util.UUID;

/** Ids de las fotos. Hacen falta antes de guardar porque van dentro de la key del almacén. */
public interface PhotoIdGeneratorPort {

    /** Un UUIDv7 nuevo. */
    UUID next();
}
