ALTER TABLE inv_configuracion_empresa ADD COLUMN vender_vencidos BOOLEAN NOT NULL DEFAULT false;

UPDATE inv_contenedores c
SET estado_id = (SELECT id FROM inv_estados_contenedor WHERE codigo = 'DISPONIBLE')
WHERE c.estado_id = (SELECT id FROM inv_estados_contenedor WHERE codigo = 'AGOTADO')
  AND (SELECT COALESCE(SUM(o.cantidad), 0) FROM inv_operaciones o WHERE o.contenedor_id = c.id AND o.activo) > 0;

-- Los duplicados solo se fusionan si no hay datos que elegir; si difieren, decide una persona.
DO $$
DECLARE conflictos TEXT;
BEGIN
    SELECT string_agg(format('empresa %s, producto %s, lote %s (ids %s)', empresa_id, producto_id, numero_lote, ids), '; ')
    INTO conflictos
    FROM (SELECT empresa_id, producto_id, numero_lote, string_agg(id::text, ',' ORDER BY id) AS ids
          FROM inv_lotes
          GROUP BY empresa_id, producto_id, numero_lote
          HAVING COUNT(DISTINCT fecha_vencimiento) > 1 OR COUNT(DISTINCT estado) > 1
              OR COUNT(DISTINCT proveedor_id) > 1) d;
    IF conflictos IS NOT NULL THEN
        RAISE EXCEPTION 'Hay lotes repetidos con datos distintos; unificalos a mano antes de migrar: %', conflictos;
    END IF;
END;
$$;

CREATE TEMPORARY TABLE lotes_repetidos ON COMMIT DROP AS
SELECT l.id, d.destino, d.fecha_vencimiento, d.proveedor_id, d.fecha_produccion
FROM inv_lotes l
JOIN (SELECT empresa_id, producto_id, numero_lote, MIN(id) AS destino, MAX(fecha_vencimiento) AS fecha_vencimiento,
             MAX(proveedor_id) AS proveedor_id, MAX(fecha_produccion) AS fecha_produccion
      FROM inv_lotes GROUP BY empresa_id, producto_id, numero_lote HAVING COUNT(*) > 1) d
  USING (empresa_id, producto_id, numero_lote);

UPDATE inv_lotes l
SET fecha_vencimiento = r.fecha_vencimiento, proveedor_id = r.proveedor_id, fecha_produccion = r.fecha_produccion,
    activo = true
FROM lotes_repetidos r WHERE l.id = r.destino AND r.id = r.destino;

UPDATE inv_contenedores c SET lote_id = r.destino FROM lotes_repetidos r WHERE c.lote_id = r.id AND r.id <> r.destino;

DELETE FROM inv_lotes l USING lotes_repetidos r WHERE l.id = r.id AND r.id <> r.destino;

ALTER TABLE inv_lotes ADD CONSTRAINT uq_lotes_empresa_producto_numero UNIQUE (empresa_id, producto_id, numero_lote);

CREATE FUNCTION inv_kardex_solo_insercion() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION 'El kardex es de solo insercion: corrige con un movimiento nuevo' USING ERRCODE = '23514';
END;
$$;

CREATE TRIGGER inv_operaciones_solo_insercion BEFORE UPDATE OR DELETE ON inv_operaciones
    FOR EACH ROW EXECUTE FUNCTION inv_kardex_solo_insercion();

CREATE FUNCTION inv_impedir_saldo_negativo() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    -- Sin este bloqueo dos transacciones simultaneas no ven la salida de la otra.
    PERFORM 1 FROM inv_contenedores WHERE id = NEW.contenedor_id FOR NO KEY UPDATE;
    IF (SELECT SUM(cantidad) FROM inv_operaciones WHERE contenedor_id = NEW.contenedor_id AND activo) < 0 THEN
        RAISE EXCEPTION 'El contenedor % quedaria con saldo negativo', NEW.contenedor_id USING ERRCODE = '23514';
    END IF;
    RETURN NULL;
END;
$$;

CREATE CONSTRAINT TRIGGER inv_operaciones_saldo_no_negativo AFTER INSERT ON inv_operaciones
    DEFERRABLE INITIALLY DEFERRED FOR EACH ROW WHEN (NEW.cantidad < 0)
    EXECUTE FUNCTION inv_impedir_saldo_negativo();
