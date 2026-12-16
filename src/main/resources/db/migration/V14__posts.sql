-- Publicaciones: quien participó en un plan elige fotos de su álbum (ya revelado), una de portada, un título y un lugar.
-- Todas las fotos de una publicación son del álbum de su evento: lo comprueba el servicio al crear y al editar.

CREATE TABLE post (
  id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  author_id      UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  event_id       UUID NOT NULL REFERENCES event(id) ON DELETE CASCADE,
  title          VARCHAR(100) NOT NULL,
  place_name     VARCHAR(150) NOT NULL,
  lat            NUMERIC(9,6) NOT NULL,
  lon            NUMERIC(9,6) NOT NULL,
  cover_photo_id UUID NOT NULL,
  created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at     TIMESTAMPTZ NOT NULL DEFAULT now()
);
-- Publicaciones de una persona de la más reciente a la más antigua (perfil y feed)
CREATE INDEX idx_post_author_created ON post (author_id, created_at DESC, id DESC);
CREATE INDEX idx_post_event ON post (event_id);

-- Las fotos de cada publicación, en el orden en que se enseñan
CREATE TABLE post_photo (
  post_id  UUID NOT NULL REFERENCES post(id) ON DELETE CASCADE,
  photo_id UUID NOT NULL REFERENCES photo(id) ON DELETE CASCADE,
  position SMALLINT NOT NULL CHECK (position >= 0),
  PRIMARY KEY (post_id, photo_id),
  UNIQUE (post_id, position)
);
CREATE INDEX idx_post_photo_photo ON post_photo (photo_id);

-- La portada es una de las fotos de la publicación. Diferida: se comprueba al hacer commit, cuando ya están las filas
-- de post_photo (al crear se inserta post antes que sus fotos, y al editar se sustituyen todas).
ALTER TABLE post ADD CONSTRAINT fk_post_cover FOREIGN KEY (id, cover_photo_id)
  REFERENCES post_photo (post_id, photo_id) DEFERRABLE INITIALLY DEFERRED;

CREATE TRIGGER trg_post_updated_at
  BEFORE UPDATE ON post
  FOR EACH ROW EXECUTE FUNCTION set_updated_at();
