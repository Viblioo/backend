-- Códigos de respaldo de la 2FA: 10 por usuario, cada uno de un solo uso. Solo se guarda su SHA-256.
CREATE TABLE user_2fa_backup_code (
  user_id    UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  code_hash  CHAR(64) NOT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  used_at    TIMESTAMPTZ,
  PRIMARY KEY (user_id, code_hash)
);

-- Cuenta borrada: no puede volver a tener un email o username que se reutilice. La fila se queda (gastos, mensajes
-- del chat...) pero sin datos personales; el servicio la anonimiza al borrar.
CREATE INDEX idx_users_deleted ON users (deleted_at) WHERE status = 'deleted';
