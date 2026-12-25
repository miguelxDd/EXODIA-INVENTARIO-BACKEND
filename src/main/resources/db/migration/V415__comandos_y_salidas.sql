CREATE TABLE inv_comandos (
    empresa_id BIGINT NOT NULL REFERENCES inv_empresas(id),
    operacion VARCHAR(40) NOT NULL,
    referencia VARCHAR(128) NOT NULL,
    huella CHAR(64) NOT NULL,
    resultado TEXT,
    creado_en TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (empresa_id, operacion, referencia)
);

CREATE TABLE inv_salidas_venta (
    empresa_id BIGINT NOT NULL REFERENCES inv_empresas(id),
    venta_id BIGINT NOT NULL CHECK (venta_id > 0),
    origen VARCHAR(30) NOT NULL,
    origen_id BIGINT NOT NULL,
    PRIMARY KEY (empresa_id, venta_id)
);

INSERT INTO inv_salidas_venta
SELECT empresa_id, referencia_id, 'inv_ordenes_picking', id FROM inv_ordenes_picking
WHERE tipo_referencia = 'VENTA' AND estado = 'COMPLETADO' AND referencia_id IS NOT NULL
UNION ALL
SELECT empresa_id, referencia_id, 'inv_ajustes', id FROM inv_ajustes
WHERE tipo_referencia = 'VENTA' AND estado = 'APLICADO' AND referencia_id IS NOT NULL;

CREATE FUNCTION inv_registrar_salida_venta() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF TG_OP = 'UPDATE' AND OLD.estado = NEW.estado AND OLD.tipo_referencia = 'VENTA'
       AND OLD.referencia_id = NEW.referencia_id AND OLD.empresa_id = NEW.empresa_id THEN
        RETURN NEW;
    END IF;
    INSERT INTO inv_salidas_venta (empresa_id, venta_id, origen, origen_id)
    VALUES (NEW.empresa_id, NEW.referencia_id, TG_TABLE_NAME, NEW.id);
    RETURN NEW;
END;
$$;

CREATE TRIGGER inv_picking_venta AFTER INSERT OR UPDATE ON inv_ordenes_picking
    FOR EACH ROW WHEN (NEW.estado = 'COMPLETADO' AND NEW.tipo_referencia = 'VENTA')
    EXECUTE FUNCTION inv_registrar_salida_venta();

CREATE TRIGGER inv_ajuste_venta AFTER INSERT OR UPDATE ON inv_ajustes
    FOR EACH ROW WHEN (NEW.estado = 'APLICADO' AND NEW.tipo_referencia = 'VENTA')
    EXECUTE FUNCTION inv_registrar_salida_venta();
