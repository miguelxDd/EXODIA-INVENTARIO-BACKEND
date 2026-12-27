ALTER TABLE inv_cambios_unidad
    ALTER COLUMN consecutivo DROP NOT NULL,
    ALTER COLUMN numero DROP NOT NULL;

-- Sin aplicar no hay documento que cite el número, así que se devuelve para no dejar huecos.
UPDATE inv_cambios_unidad SET consecutivo = NULL, numero = NULL WHERE estado IN ('BLOQUEADO', 'LIBERADO');

ALTER TABLE inv_cambios_unidad ADD CONSTRAINT ck_cambios_unidad_numero CHECK (
    (numero IS NULL) = (consecutivo IS NULL) AND (numero IS NOT NULL OR estado IN ('BLOQUEADO', 'LIBERADO')));

-- Lo que devuelve va dentro del mensaje, y nulo significa producto libre.
CREATE OR REPLACE FUNCTION inv_candado_producto(empresa BIGINT, producto BIGINT) RETURNS text LANGUAGE plpgsql AS $$
DECLARE
    retenido text;
BEGIN
    SELECT COALESCE(numero, 'en preparación') INTO retenido FROM inv_cambios_unidad
    WHERE empresa_id = empresa AND producto_id = producto AND estado IN ('BLOQUEADO', 'APLICADO');
    IF retenido IS NOT NULL THEN
        RETURN retenido;
    END IF;
    PERFORM pg_advisory_xact_lock_shared(hashtextextended('inv-bloqueo:' || empresa || ':' || producto, 0));
    SELECT COALESCE(numero, 'en preparación') INTO retenido FROM inv_cambios_unidad
    WHERE empresa_id = empresa AND producto_id = producto AND estado IN ('BLOQUEADO', 'APLICADO');
    RETURN retenido;
END;
$$;
