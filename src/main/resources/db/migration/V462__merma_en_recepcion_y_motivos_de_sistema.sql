ALTER TABLE inv_recepcion_lineas ADD COLUMN cantidad_merma NUMERIC(18,6) NOT NULL DEFAULT 0;

-- Solo donde el contenedor aparece una vez en la recepción: si no, no se sabe de qué línea fue.
UPDATE inv_recepcion_lineas l SET cantidad_merma = m.total
FROM (
    SELECT r.id AS recepcion_id, x.contenedor_id, SUM(x.cantidad_merma) AS total
    FROM inv_registros_merma x
    JOIN inv_recepciones r ON r.empresa_id = x.empresa_id
     AND x.comentarios = 'Recepcion ' || r.numero_recepcion
    GROUP BY r.id, x.contenedor_id
) m
WHERE l.recepcion_id = m.recepcion_id AND l.contenedor_id = m.contenedor_id
  AND (SELECT COUNT(*) FROM inv_recepcion_lineas o
       WHERE o.recepcion_id = l.recepcion_id AND o.contenedor_id = l.contenedor_id) = 1;

UPDATE inv_configuracion_empresa SET metodo_costo = 'PROMEDIO_PONDERADO'
WHERE metodo_costo <> 'PROMEDIO_PONDERADO';

INSERT INTO inv_motivos_ajuste (empresa_id, codigo, nombre)
SELECT e.id, m.codigo, m.nombre
FROM inv_empresas e
CROSS JOIN (VALUES
    ('FALTANTE_TRASLADO', 'Faltante en el traslado'),
    ('DIFERENCIA_CONTEO', 'Diferencia de conteo'),
    ('PRODUCTO_DANADO', 'Producto dañado'),
    ('PRODUCTO_VENCIDO', 'Producto vencido'),
    ('ERROR_REGISTRO', 'Error de registro'),
    ('OTRO', 'Otro motivo')
) AS m(codigo, nombre)
ON CONFLICT (empresa_id, codigo) DO NOTHING;
