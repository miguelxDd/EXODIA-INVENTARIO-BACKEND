INSERT INTO inv_tipos_operacion (codigo, nombre, signo) VALUES
    ('SALIDA_CAMBIO_UNIDAD', 'Salida por cambio de unidad base', -1),
    ('ENTRADA_CAMBIO_UNIDAD', 'Entrada por cambio de unidad base', 1);

CREATE TABLE inv_cambios_unidad (
    id                  BIGSERIAL NOT NULL UNIQUE,
    empresa_id          BIGINT NOT NULL REFERENCES inv_empresas(id),
    cambio_id           UUID NOT NULL,
    producto_id         BIGINT NOT NULL,
    unidad_anterior_id  BIGINT NOT NULL REFERENCES inv_unidades(id),
    unidad_nueva_id     BIGINT NOT NULL REFERENCES inv_unidades(id),
    factor_numerador    NUMERIC(30,12) NOT NULL CHECK (factor_numerador > 0),
    factor_denominador  NUMERIC(30,12) NOT NULL CHECK (factor_denominador > 0),
    decimales           SMALLINT NOT NULL CHECK (decimales BETWEEN 0 AND 6),
    consecutivo         BIGINT NOT NULL,
    numero              VARCHAR(20) NOT NULL,
    estado              VARCHAR(12) NOT NULL CHECK (estado IN ('BLOQUEADO', 'APLICADO', 'FINALIZADO', 'LIBERADO')),
    huella              CHAR(64) NOT NULL,
    resultado           TEXT NOT NULL,
    creado_en           TIMESTAMPTZ NOT NULL DEFAULT now(),
    creado_por          BIGINT,
    aplicado_en         TIMESTAMPTZ,
    modificado_en       TIMESTAMPTZ NOT NULL DEFAULT now(),
    modificado_por      BIGINT,
    PRIMARY KEY (empresa_id, cambio_id),
    CONSTRAINT uq_cambios_unidad_numero UNIQUE (empresa_id, consecutivo)
);

CREATE UNIQUE INDEX uq_cambios_unidad_candado ON inv_cambios_unidad(empresa_id, producto_id)
    WHERE estado IN ('BLOQUEADO', 'APLICADO');

-- Devuelve el número del cambio que retiene el producto. Se mira antes de pedir el candado compartido para que
-- quien ya tiene filas bloqueadas no espere a la conversión, que las necesita.
CREATE FUNCTION inv_candado_producto(empresa BIGINT, producto BIGINT) RETURNS text LANGUAGE plpgsql AS $$
DECLARE
    retenido text;
BEGIN
    SELECT numero INTO retenido FROM inv_cambios_unidad
    WHERE empresa_id = empresa AND producto_id = producto AND estado IN ('BLOQUEADO', 'APLICADO');
    IF retenido IS NOT NULL THEN
        RETURN retenido;
    END IF;
    PERFORM pg_advisory_xact_lock_shared(hashtextextended('inv-bloqueo:' || empresa || ':' || producto, 0));
    SELECT numero INTO retenido FROM inv_cambios_unidad
    WHERE empresa_id = empresa AND producto_id = producto AND estado IN ('BLOQUEADO', 'APLICADO');
    RETURN retenido;
END;
$$;

CREATE FUNCTION inv_exigir_producto_libre() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE
    retenido text;
BEGIN
    IF TG_TABLE_NAME = 'inv_operaciones' THEN
        IF EXISTS (SELECT 1 FROM inv_tipos_operacion WHERE id = NEW.tipo_operacion_id
                   AND codigo IN ('SALIDA_CAMBIO_UNIDAD', 'ENTRADA_CAMBIO_UNIDAD')) THEN
            RETURN NEW;
        END IF;
    END IF;
    retenido := inv_candado_producto(NEW.empresa_id, NEW.producto_id);
    IF retenido IS NOT NULL THEN
        RAISE EXCEPTION 'Producto en cambio de unidad (%)', retenido USING ERRCODE = 'EXCU1';
    END IF;
    RETURN NEW;
END;
$$;

CREATE TRIGGER inv_operaciones_producto_libre BEFORE INSERT ON inv_operaciones
    FOR EACH ROW EXECUTE FUNCTION inv_exigir_producto_libre();
CREATE TRIGGER inv_reservas_producto_libre BEFORE INSERT ON inv_reservas
    FOR EACH ROW EXECUTE FUNCTION inv_exigir_producto_libre();

-- La entrada del cambio repone lo que ya estaba en la ubicación, aunque esté desactivada.
CREATE OR REPLACE FUNCTION inv_exigir_destino_activo() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF EXISTS (SELECT 1 FROM inv_tipos_operacion WHERE id = NEW.tipo_operacion_id
               AND codigo = 'ENTRADA_CAMBIO_UNIDAD') THEN
        RETURN NEW;
    END IF;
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
