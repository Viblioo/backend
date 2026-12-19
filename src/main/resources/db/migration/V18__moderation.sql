-- Denuncias: la tabla report existe desde V6, pero no se usaba. También se pueden denunciar publicaciones (V14)
-- y sus comentarios (V16). Los mensajes del chat dejan de ser denunciables: son privados.
ALTER TABLE report DROP CONSTRAINT report_target_type_check;
ALTER TABLE report ADD CONSTRAINT report_target_type_check
  CHECK (target_type IN ('user','event','photo','comment','post','post_comment'));

-- Una denuncia abierta por persona y cosa: repetirla devuelve la misma
CREATE UNIQUE INDEX uq_report_open ON report (reporter_id, target_type, target_id) WHERE status = 'open';

-- Todas las denuncias de una misma cosa, para quien las revise
CREATE INDEX idx_report_target ON report (target_type, target_id);

-- Expulsado de un plan: distinto de 'left' (se fue por su cuenta), porque no puede volver a unirse. Las expulsiones
-- anteriores quedaron como 'left' y no se pueden distinguir: se quedan así.
ALTER TABLE event_participant DROP CONSTRAINT event_participant_status_check;
ALTER TABLE event_participant ADD CONSTRAINT event_participant_status_check
  CHECK (status IN ('invited','requested','accepted','declined','left','removed'));
