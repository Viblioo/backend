-- "No me interesa": personas y planes que un usuario no quiere que se le vuelvan a recomendar.
-- target_id sin clave ajena porque apunta a users o a event según target_type; si el objetivo ya no existe, la fila no
-- hace nada.
CREATE TABLE discovery_dismissal (
  user_id     UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  target_type VARCHAR(10) NOT NULL CHECK (target_type IN ('user','event')),
  target_id   UUID NOT NULL,
  created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
  PRIMARY KEY (user_id, target_type, target_id)
);
