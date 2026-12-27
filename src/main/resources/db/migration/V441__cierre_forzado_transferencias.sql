INSERT INTO inv_tipos_ajuste (codigo, nombre) VALUES ('FALTANTE_TRANSFERENCIA', 'Faltante en transferencia');

ALTER TABLE inv_transferencias
    ADD COLUMN motivo_cierre TEXT,
    ADD COLUMN fecha_cierre TIMESTAMPTZ,
    ADD COLUMN ajuste_cierre_id BIGINT REFERENCES inv_ajustes(id);
