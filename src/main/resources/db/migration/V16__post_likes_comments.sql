-- Likes y comentarios de publicaciones. Los contadores no se guardan en post: se cuentan al leer (con los índices de
-- abajo es una lectura del índice por publicación). Así un like no toca la fila de post: ni cambia updated_at (que es
-- la fecha de la última edición) ni compite con el bloqueo que toma la edición.

CREATE TABLE post_like (
  post_id    UUID NOT NULL REFERENCES post(id) ON DELETE CASCADE,
  user_id    UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  PRIMARY KEY (post_id, user_id)
);
CREATE INDEX idx_post_like_user ON post_like (user_id);

-- Comentarios planos (sin respuestas). Se borran de verdad: no queda rastro de un comentario eliminado.
CREATE TABLE post_comment (
  id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  post_id    UUID NOT NULL REFERENCES post(id) ON DELETE CASCADE,
  author_id  UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  body       VARCHAR(1000) NOT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
-- Los comentarios de una publicación en orden de conversación, y el recuento
CREATE INDEX idx_post_comment_post ON post_comment (post_id, created_at, id);
CREATE INDEX idx_post_comment_author ON post_comment (author_id);
