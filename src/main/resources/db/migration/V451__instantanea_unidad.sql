ALTER TABLE inv_ajuste_lineas ADD COLUMN unidad_id BIGINT REFERENCES inv_unidades(id);
ALTER TABLE inv_conteo_lineas ADD COLUMN unidad_id BIGINT REFERENCES inv_unidades(id);
ALTER TABLE inv_registros_merma ADD COLUMN unidad_id BIGINT REFERENCES inv_unidades(id);

UPDATE inv_ajuste_lineas l SET unidad_id = o.unidad_id FROM inv_operaciones o WHERE o.id = l.operacion_id;
UPDATE inv_registros_merma m SET unidad_id = o.unidad_id FROM inv_operaciones o WHERE o.id = m.operacion_id;
UPDATE inv_conteo_lineas l SET unidad_id = o.unidad_id FROM inv_operaciones o
WHERE o.tipo_referencia = 'CONTEO_FISICO' AND o.referencia_id = l.conteo_fisico_id
  AND o.referencia_linea_id = l.id AND o.contenedor_id = l.contenedor_id;

-- Sin operación propia vale la unidad que tenía el contenedor al crear la línea, según su kardex.
UPDATE inv_ajuste_lineas l SET unidad_id = COALESCE(
    (SELECT o.unidad_id FROM inv_operaciones o WHERE o.contenedor_id = l.contenedor_id
       AND o.creado_en <= l.creado_en ORDER BY o.creado_en DESC, o.id DESC LIMIT 1),
    (SELECT c.unidad_id FROM inv_contenedores c WHERE c.id = l.contenedor_id))
WHERE l.unidad_id IS NULL;
UPDATE inv_conteo_lineas l SET unidad_id = COALESCE(
    (SELECT o.unidad_id FROM inv_operaciones o WHERE o.contenedor_id = l.contenedor_id
       AND o.creado_en <= l.creado_en ORDER BY o.creado_en DESC, o.id DESC LIMIT 1),
    (SELECT c.unidad_id FROM inv_contenedores c WHERE c.id = l.contenedor_id))
WHERE l.unidad_id IS NULL;
UPDATE inv_registros_merma m SET unidad_id = COALESCE(
    (SELECT o.unidad_id FROM inv_operaciones o WHERE o.contenedor_id = m.contenedor_id
       AND o.creado_en <= m.creado_en ORDER BY o.creado_en DESC, o.id DESC LIMIT 1),
    (SELECT c.unidad_id FROM inv_contenedores c WHERE c.id = m.contenedor_id))
WHERE m.unidad_id IS NULL;

ALTER TABLE inv_ajuste_lineas ALTER COLUMN unidad_id SET NOT NULL;
ALTER TABLE inv_conteo_lineas ALTER COLUMN unidad_id SET NOT NULL;
ALTER TABLE inv_registros_merma ALTER COLUMN unidad_id SET NOT NULL;
