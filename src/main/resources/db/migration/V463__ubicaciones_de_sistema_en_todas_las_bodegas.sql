-- Bodegas anteriores al alta automática: sin standby ni temporal no se podía apartar un contenedor.
INSERT INTO inv_ubicaciones (bodega_id, codigo, nombre, tipo_ubicacion, permite_picking, permite_reserva)
SELECT b.id,
       CASE WHEN EXISTS (SELECT 1 FROM inv_ubicaciones u WHERE u.bodega_id = b.id AND u.codigo = t.codigo)
            THEN t.codigo || '-SIS' ELSE t.codigo END,
       t.nombre, t.tipo, FALSE, FALSE
FROM inv_bodegas b
CROSS JOIN (VALUES ('STANDBY', 'Standby', 'STANDBY'), ('TEMPORAL', 'Temporal', 'TEMPORAL')) AS t(codigo, nombre, tipo)
WHERE b.activo
  AND NOT EXISTS (SELECT 1 FROM inv_ubicaciones u
                  WHERE u.bodega_id = b.id AND u.tipo_ubicacion = t.tipo AND u.activo);

UPDATE inv_bodegas b SET ubicacion_standby_id =
    (SELECT MIN(u.id) FROM inv_ubicaciones u
     WHERE u.bodega_id = b.id AND u.tipo_ubicacion = 'STANDBY' AND u.activo)
WHERE b.ubicacion_standby_id IS NULL AND b.activo;
