ALTER TABLE inv_ordenes_picking
    ADD COLUMN motivo_cierre VARCHAR(500),
    ADD COLUMN cerrado_en TIMESTAMPTZ;

-- La salida de una venta se registra desde el primer surtido, no solo al completar la orden.
CREATE FUNCTION inv_registrar_salida_picking() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF EXISTS (SELECT 1 FROM inv_salidas_venta WHERE empresa_id = NEW.empresa_id AND venta_id = NEW.referencia_id
                  AND origen = TG_TABLE_NAME AND origen_id = NEW.id) THEN
        RETURN NEW;
    END IF;
    INSERT INTO inv_salidas_venta (empresa_id, venta_id, origen, origen_id)
    VALUES (NEW.empresa_id, NEW.referencia_id, TG_TABLE_NAME, NEW.id);
    RETURN NEW;
END;
$$;

DROP TRIGGER inv_picking_venta ON inv_ordenes_picking;
CREATE TRIGGER inv_picking_venta AFTER INSERT OR UPDATE ON inv_ordenes_picking
    FOR EACH ROW WHEN (NEW.estado IN ('PARCIAL', 'COMPLETADO') AND NEW.tipo_referencia = 'VENTA')
    EXECUTE FUNCTION inv_registrar_salida_picking();
