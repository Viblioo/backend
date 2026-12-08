-- Álbum secreto: lo que le falta a photo (V5) para el flujo de subida con URL firmada.
-- Una foto nace 'processing' al pedir la URL y pasa a 'ready' cuando la app confirma y el servidor comprueba el fichero.

ALTER TABLE photo ADD COLUMN content_type VARCHAR(30);
ALTER TABLE photo ADD COLUMN uploaded_at  TIMESTAMPTZ;   -- cuándo se confirmó; null mientras 'processing'
ALTER TABLE photo ADD COLUMN blur_hash    VARCHAR(166);  -- versión borrosa: lo único que se enseña hasta endsAt

ALTER TABLE photo ADD CONSTRAINT uq_photo_storage_key UNIQUE (storage_key);

-- Una foto visible siempre tiene lo necesario para pintarla borrosa
ALTER TABLE photo ADD CONSTRAINT ck_photo_ready_complete CHECK (
  status <> 'ready'
  OR (uploaded_at IS NOT NULL AND blur_hash IS NOT NULL AND width IS NOT NULL AND height IS NOT NULL)
);

-- Galería: de la más reciente a la más antigua, solo las listas
CREATE INDEX idx_photo_gallery ON photo (album_id, uploaded_at DESC, id DESC) WHERE status = 'ready';

-- Límites de subidas pendientes y limpieza de las abandonadas
CREATE INDEX idx_photo_pending ON photo (album_id, uploader_id, created_at) WHERE status = 'processing';
CREATE INDEX idx_photo_pending_created ON photo (created_at) WHERE status = 'processing';

-- Cada plan tiene su álbum desde que se crea: los que ya existen también
INSERT INTO album (event_id) SELECT id FROM event ON CONFLICT (event_id) DO NOTHING;
