CREATE FUNCTION inv_exigir_destino_activo() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    -- FOR SHARE espera a una desactivacion en curso y vuelve a leer la fila.
    PERFORM 1 FROM inv_ubicaciones u JOIN inv_bodegas b ON b.id = NEW.bodega_id
    WHERE u.id = NEW.ubicacion_id AND u.activo AND b.activo
    FOR SHARE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'La bodega % o la ubicacion % estan desactivadas', NEW.bodega_id, NEW.ubicacion_id
            USING ERRCODE = '23514';
    END IF;
    RETURN NEW;
END;
$$;

CREATE TRIGGER inv_operaciones_destino_activo BEFORE INSERT ON inv_operaciones
    FOR EACH ROW WHEN (NEW.cantidad > 0) EXECUTE FUNCTION inv_exigir_destino_activo();
