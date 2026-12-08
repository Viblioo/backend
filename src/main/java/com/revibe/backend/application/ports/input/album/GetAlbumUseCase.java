package com.revibe.backend.application.ports.input.album;

/** La galería del álbum: fase, contadores y una página de fotos (borrosas o nítidas según la fase). */
public interface GetAlbumUseCase {

    AlbumPage get(GetAlbumQuery query);
}
