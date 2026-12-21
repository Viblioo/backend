-- Banear desde una denuncia. La cuenta pasa a 'suspended' (el CHECK de V1 ya lo permite y el login ya la rechaza) y aquí
-- queda quién, cuándo y por qué motivo de denuncia. Al quitar el baneo vuelven a null.
ALTER TABLE users ADD COLUMN banned_at TIMESTAMPTZ;
ALTER TABLE users ADD COLUMN banned_by UUID REFERENCES users(id) ON DELETE SET NULL;
ALTER TABLE users ADD COLUMN ban_reason VARCHAR(30);

-- De quién es lo denunciado, apuntado al denunciar: así se le puede banear aunque ya lo haya borrado
ALTER TABLE report ADD COLUMN target_author_id UUID REFERENCES users(id) ON DELETE SET NULL;
UPDATE report r SET target_author_id = CASE r.target_type
    WHEN 'user' THEN (SELECT id FROM users WHERE id = r.target_id)
    WHEN 'event' THEN (SELECT owner_id FROM event WHERE id = r.target_id)
    WHEN 'photo' THEN (SELECT uploader_id FROM photo WHERE id = r.target_id)
    WHEN 'post' THEN (SELECT author_id FROM post WHERE id = r.target_id)
    WHEN 'post_comment' THEN (SELECT author_id FROM post_comment WHERE id = r.target_id)
  END;

-- Todas las denuncias abiertas contra alguien y lo suyo, para cerrarlas al banearle
CREATE INDEX idx_report_target_author ON report (target_author_id) WHERE status = 'open';
