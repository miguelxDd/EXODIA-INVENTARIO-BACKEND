CREATE TABLE inv_documentos_respaldo (
    empresa_id       BIGINT NOT NULL REFERENCES inv_empresas(id),
    tipo_referencia  VARCHAR(30) NOT NULL,
    referencia_id    BIGINT NOT NULL,
    tipo_documento   VARCHAR(10),
    numero_documento VARCHAR(100),
    fecha_documento  DATE,
    tercero_id       BIGINT,
    tercero_nombre   VARCHAR(250),
    tercero_pais     VARCHAR(10),
    creado_en        TIMESTAMPTZ NOT NULL DEFAULT now(),
    creado_por       BIGINT,
    PRIMARY KEY (empresa_id, tipo_referencia, referencia_id)
);

CREATE TRIGGER inv_documentos_respaldo_solo_insercion BEFORE UPDATE OR DELETE ON inv_documentos_respaldo
    FOR EACH ROW EXECUTE FUNCTION inv_kardex_solo_insercion();

CREATE INDEX idx_ajuste_lineas_operacion ON inv_ajuste_lineas(operacion_id);
CREATE INDEX idx_registros_merma_operacion ON inv_registros_merma(operacion_id);

-- Junta cada movimiento valorizado con su documento de respaldo; sin documento, las salidas llevan el interno.
CREATE VIEW inv_v_registro AS
SELECT c.operacion_id, c.empresa_id, c.producto_id, c.bodega_id, c.unidad_id, c.fecha, n.correlativo,
       t.codigo AS tipo_operacion, c.cantidad, c.costo_unitario, c.importe, c.saldo_cantidad, c.saldo_importe,
       c.interno, c.origen_costo,
       COALESCE(d.tipo_documento, dv.tipo_documento, CASE WHEN i.numero IS NOT NULL THEN 'INTERNO' END) AS tipo_documento,
       COALESCE(d.numero_documento, dv.numero_documento, i.numero) AS numero_documento,
       COALESCE(d.fecha_documento, dv.fecha_documento, CASE WHEN i.numero IS NOT NULL THEN c.fecha END) AS fecha_documento,
       COALESCE(d.tercero_id, dv.tercero_id, c.tercero_id) AS tercero_id,
       COALESCE(d.tercero_nombre, dv.tercero_nombre, c.tercero_nombre) AS tercero_nombre,
       COALESCE(d.tercero_pais, dv.tercero_pais, c.tercero_pais) AS tercero_pais
FROM inv_costos_operacion c
JOIN inv_operaciones o ON o.id = c.operacion_id
JOIN inv_tipos_operacion t ON t.id = o.tipo_operacion_id
LEFT JOIN inv_registro_control n ON n.operacion_id = c.operacion_id
LEFT JOIN inv_registros_merma m ON t.codigo = 'MERMA' AND m.operacion_id = o.id
LEFT JOIN inv_documentos_respaldo d ON d.empresa_id = c.empresa_id
     AND d.tipo_referencia = CASE WHEN m.id IS NOT NULL THEN 'MERMA' ELSE o.tipo_referencia END
     AND d.referencia_id = COALESCE(m.id, o.referencia_id)
LEFT JOIN inv_ordenes_picking p ON o.tipo_referencia = 'PICKING' AND p.id = o.referencia_id
LEFT JOIN inv_documentos_respaldo dv ON dv.empresa_id = c.empresa_id
     AND dv.tipo_referencia = 'VENTA' AND p.tipo_referencia = 'VENTA' AND dv.referencia_id = p.referencia_id
LEFT JOIN LATERAL (
    SELECT COALESCE(
        p.numero_orden,
        (SELECT a.numero_ajuste FROM inv_ajuste_lineas al JOIN inv_ajustes a ON a.id = al.ajuste_id
         WHERE al.operacion_id = o.id LIMIT 1),
        CASE WHEN m.id IS NOT NULL THEN 'MERMA-' || m.id END,
        (SELECT r.numero_recepcion FROM inv_recepciones r
         WHERE t.codigo = 'SALDO_INICIAL' AND o.tipo_referencia = 'RECEPCION' AND r.id = o.referencia_id)
    ) AS numero
) i ON true;
