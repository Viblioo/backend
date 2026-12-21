-- La fecha de fin del evento es obligatoria (la API ya la exigía al crear).
-- Si alguna fila tuviera ends_at a NULL, la migración falla a propósito: hay que corregirla a mano
-- en vez de inventarse una fecha.
ALTER TABLE event ALTER COLUMN ends_at SET NOT NULL;

ALTER TABLE event DROP CONSTRAINT event_check;
ALTER TABLE event ADD CONSTRAINT event_ends_after_starts CHECK (ends_at > starts_at);
