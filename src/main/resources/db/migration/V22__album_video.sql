-- Vídeos en el álbum secreto. Comparten tabla con las fotos (photo): el flujo de subida, la galería, los likes y las
-- denuncias son los mismos. Un vídeo lleva además su duración y una portada (poster) que la app sube a la vez.
-- Fotos y vídeos solo se pueden hacer con la cámara de la app durante el plan: captured_at es cuándo se hicieron.

ALTER TABLE photo ADD COLUMN media_type  VARCHAR(5) NOT NULL DEFAULT 'photo'
                                         CHECK (media_type IN ('photo','video'));
ALTER TABLE photo ADD COLUMN duration_ms INT CHECK (duration_ms IS NULL OR duration_ms > 0);
ALTER TABLE photo ADD COLUMN poster_key  TEXT;
ALTER TABLE photo ADD COLUMN captured_at TIMESTAMPTZ;   -- null en las fotos subidas antes de esta migración

-- Un vídeo siempre sabe cuánto dura y dónde está su portada; una foto no tiene ninguna de las dos
ALTER TABLE photo ADD CONSTRAINT ck_photo_media_complete CHECK (
  (media_type = 'photo' AND duration_ms IS NULL AND poster_key IS NULL)
  OR (media_type = 'video' AND duration_ms IS NOT NULL AND poster_key IS NOT NULL)
);

ALTER TABLE photo ADD CONSTRAINT uq_photo_poster_key UNIQUE (poster_key);
