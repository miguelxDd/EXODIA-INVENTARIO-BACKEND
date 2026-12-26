ALTER TABLE inv_configuracion_empresa ADD COLUMN dias_alerta_critica INTEGER NOT NULL DEFAULT 30;

ALTER TABLE inv_conteos_fisicos
    ADD COLUMN ciego BOOLEAN NOT NULL DEFAULT false,
    ADD COLUMN alcance_tipo VARCHAR(20),
    ADD COLUMN alcance_id BIGINT;
ALTER TABLE inv_conteo_lineas ADD COLUMN contado_por BIGINT;

CREATE INDEX idx_operaciones_ubicacion_fecha ON inv_operaciones(ubicacion_id, fecha_operacion DESC);
CREATE INDEX idx_operaciones_bodega_fecha ON inv_operaciones(bodega_id, fecha_operacion DESC);
CREATE INDEX idx_recepcion_lineas_contenedor ON inv_recepcion_lineas(contenedor_id);
CREATE INDEX idx_transferencia_contenedores_pendientes ON inv_transferencia_contenedores(contenedor_id)
    WHERE recibido = false;
