-- Chat de los planes: sustituye la tabla message de V6 (sin uso en el código) por event_message.
-- Se envía por REST y se reparte por WebSocket/STOMP; esta tabla es la fuente de verdad.
DROP TABLE message;

CREATE TABLE event_message (
  id                UUID PRIMARY KEY,                                  -- UUIDv7 generado en la app (ordenable)
  event_id          UUID NOT NULL REFERENCES event(id) ON DELETE CASCADE,
  sender_id         UUID REFERENCES users(id) ON DELETE SET NULL,       -- NULL en mensajes system
  type              VARCHAR(12) NOT NULL
                    CHECK (type IN ('text','system','expense')),
  body              TEXT,
  payload           JSONB,                                             -- datos estructurados según type
  client_message_id UUID,                                              -- idempotencia de reintentos del cliente
  created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
  edited_at         TIMESTAMPTZ,
  deleted_at        TIMESTAMPTZ,                                       -- borrado suave
  CHECK (type <> 'text' OR body IS NOT NULL),
  UNIQUE (sender_id, client_message_id)
);
-- Paginación por cursor: WHERE event_id = ? AND id < ? ORDER BY id DESC
CREATE INDEX idx_event_message_event ON event_message (event_id, id DESC);

ALTER TABLE event_participant
  ADD CONSTRAINT fk_event_participant_last_read_message
  FOREIGN KEY (last_read_message_id) REFERENCES event_message(id) ON DELETE SET NULL;