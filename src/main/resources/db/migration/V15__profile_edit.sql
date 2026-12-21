-- Editar perfil: el username se puede cambiar, pero como mucho una vez cada 14 días (lo comprueba el servicio).
-- NULL = nunca lo ha cambiado desde que se registró.
ALTER TABLE users ADD COLUMN username_changed_at TIMESTAMPTZ;

-- Listas de seguidores y seguidos, de la relación más reciente a la más antigua
CREATE INDEX idx_follow_followed_created ON follow (followed_id, created_at DESC, follower_id DESC);
CREATE INDEX idx_follow_follower_created ON follow (follower_id, created_at DESC, followed_id DESC);
