-- Notificaciones (pantalla de actividad) y push. Las tablas notification (V6) y user_devices (V1) ya existían.

-- Último fallo de Firebase al mandar un push a este móvil. Vuelve a NULL cuando el móvil se registra de nuevo
ALTER TABLE user_devices ADD COLUMN last_error_at TIMESTAMPTZ;

-- Quiénes hay detrás de una notificación agrupada ("ana y 3 más"), sin repetir. from_user_id es el último
ALTER TABLE notification ADD COLUMN actor_ids UUID[] NOT NULL DEFAULT '{}';

-- Una sola notificación sin leer por (persona, tipo, cosa): las repetidas se juntan en ella (INSERT ... ON CONFLICT).
-- Al leerla sale del índice y la siguiente crea una fila nueva
CREATE UNIQUE INDEX uq_notification_unread_group ON notification (to_user_id, type, entity_id)
  WHERE read_at IS NULL AND entity_id IS NOT NULL;

-- Paginación por (created_at, id); sustituye al índice de V6, que no llevaba el id
CREATE INDEX idx_notification_user_created ON notification (to_user_id, created_at DESC, id DESC);
DROP INDEX idx_notification_user;
