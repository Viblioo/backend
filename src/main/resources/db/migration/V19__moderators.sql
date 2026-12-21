-- En el álbum no hay comentarios, solo en las publicaciones (post_comment): dejan de ser denunciables. Nunca se pudo crear
-- ninguno desde la app, así que una denuncia de ese tipo no apunta a nada.
DELETE FROM report WHERE target_type = 'comment';
ALTER TABLE report DROP CONSTRAINT report_target_type_check;
ALTER TABLE report ADD CONSTRAINT report_target_type_check
  CHECK (target_type IN ('user','event','photo','post','post_comment'));

-- Moderadores: ven las denuncias y pueden borrar lo denunciado. No hay panel, se activa a mano:
--   UPDATE users SET is_moderator = true WHERE username = '...';
ALTER TABLE users ADD COLUMN is_moderator BOOLEAN NOT NULL DEFAULT false;

-- Lo que apunta el moderador al cerrar una denuncia. Solo lo ven los moderadores
ALTER TABLE report ADD COLUMN review_note VARCHAR(1000);
