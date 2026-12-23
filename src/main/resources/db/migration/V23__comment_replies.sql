-- Respuestas a comentarios, a un solo nivel: parent_id es siempre el comentario que abre el hilo (NULL en esos), nunca
-- otra respuesta; de eso se encarga la aplicación. Al borrar el comentario se van con él sus respuestas.
ALTER TABLE post_comment ADD COLUMN parent_id UUID REFERENCES post_comment(id) ON DELETE CASCADE;

-- Las respuestas de un hilo en orden, su recuento y el borrado en cascada
CREATE INDEX idx_post_comment_parent ON post_comment (parent_id, created_at, id) WHERE parent_id IS NOT NULL;
