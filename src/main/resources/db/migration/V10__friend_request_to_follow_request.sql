-- friend_request era en realidad una solicitud de seguimiento (para cuentas privadas). La amistad no se pide:
-- sale sola cuando dos usuarios se siguen mutuamente (tabla friendship).
ALTER TABLE friend_request RENAME TO follow_request;

ALTER TABLE follow_request RENAME CONSTRAINT friend_request_pkey TO follow_request_pkey;
ALTER TABLE follow_request RENAME CONSTRAINT friend_request_sender_id_fkey TO follow_request_sender_id_fkey;
ALTER TABLE follow_request RENAME CONSTRAINT friend_request_receiver_id_fkey TO follow_request_receiver_id_fkey;
ALTER TABLE follow_request RENAME CONSTRAINT friend_request_status_check TO follow_request_status_check;
ALTER TABLE follow_request RENAME CONSTRAINT friend_request_check TO follow_request_check;

ALTER INDEX idx_friend_request_receiver RENAME TO idx_follow_request_receiver;

-- Antes: una pendiente por pareja en cualquier sentido. Un seguimiento va en un solo sentido: A->B y B->A pueden
-- estar pendientes a la vez (dos cuentas privadas que se piden seguirse).
DROP INDEX uq_friend_request_pending;
CREATE UNIQUE INDEX uq_follow_request_pending
  ON follow_request (sender_id, receiver_id)
  WHERE status = 'pending';
