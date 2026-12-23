-- Likes de comentarios y respuestas. Como los de las publicaciones: el recuento no se guarda, se cuenta al leer.
CREATE TABLE post_comment_like (
  comment_id UUID NOT NULL REFERENCES post_comment(id) ON DELETE CASCADE,
  user_id    UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  PRIMARY KEY (comment_id, user_id)
);
CREATE INDEX idx_post_comment_like_user ON post_comment_like (user_id);
