ALTER TABLE inv_eventos_outbox ADD COLUMN acuse VARCHAR(100);
CREATE UNIQUE INDEX uq_evento_acuse ON inv_eventos_outbox (acuse) WHERE acuse IS NOT NULL;
