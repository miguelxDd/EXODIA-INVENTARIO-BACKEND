ALTER TABLE inv_configuracion_empresa
    ADD COLUMN metodo_costo VARCHAR(30) NOT NULL DEFAULT 'PROMEDIO_PONDERADO';

CREATE TABLE inv_costos_producto (
    empresa_id    BIGINT NOT NULL REFERENCES inv_empresas(id),
    producto_id   BIGINT NOT NULL,
    unidad_id     BIGINT NOT NULL REFERENCES inv_unidades(id),
    cantidad      NUMERIC(28,10) NOT NULL DEFAULT 0,
    importe       NUMERIC(28,10) NOT NULL DEFAULT 0,
    ultimo_costo  NUMERIC(28,10) NOT NULL DEFAULT 0,
    PRIMARY KEY (empresa_id, producto_id)
);

CREATE TABLE inv_costos_operacion (
    operacion_id    BIGINT PRIMARY KEY REFERENCES inv_operaciones(id),
    empresa_id      BIGINT NOT NULL REFERENCES inv_empresas(id),
    producto_id     BIGINT NOT NULL,
    bodega_id       BIGINT NOT NULL REFERENCES inv_bodegas(id),
    unidad_id       BIGINT NOT NULL REFERENCES inv_unidades(id),
    fecha           DATE NOT NULL,
    cantidad        NUMERIC(28,10) NOT NULL,
    costo_unitario  NUMERIC(28,10) NOT NULL,
    importe         NUMERIC(28,10) NOT NULL,
    saldo_cantidad  NUMERIC(28,10) NOT NULL,
    saldo_importe   NUMERIC(28,10) NOT NULL,
    interno         BOOLEAN NOT NULL,
    origen_costo    VARCHAR(20),
    tercero_id      BIGINT,
    tercero_nombre  VARCHAR(250),
    tercero_pais    VARCHAR(10)
);

CREATE INDEX idx_costos_operacion_producto ON inv_costos_operacion(empresa_id, producto_id, fecha, operacion_id);

CREATE TABLE inv_registro_correlativos (
    empresa_id BIGINT PRIMARY KEY REFERENCES inv_empresas(id),
    ultimo     BIGINT NOT NULL
);

CREATE TABLE inv_registro_control (
    operacion_id BIGINT PRIMARY KEY REFERENCES inv_operaciones(id),
    empresa_id   BIGINT NOT NULL REFERENCES inv_empresas(id),
    correlativo  BIGINT NOT NULL,
    CONSTRAINT uq_registro_correlativo UNIQUE (empresa_id, correlativo)
);

CREATE TRIGGER inv_costos_operacion_solo_insercion BEFORE UPDATE OR DELETE ON inv_costos_operacion
    FOR EACH ROW EXECUTE FUNCTION inv_kardex_solo_insercion();
CREATE TRIGGER inv_registro_control_solo_insercion BEFORE UPDATE OR DELETE ON inv_registro_control
    FOR EACH ROW EXECUTE FUNCTION inv_kardex_solo_insercion();

-- El correlativo se toma al confirmar: un rollback no deja huecos y el bloqueo dura solo el commit.
CREATE FUNCTION inv_numerar_registro() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE
    siguiente BIGINT;
BEGIN
    INSERT INTO inv_registro_correlativos AS r (empresa_id, ultimo) VALUES (NEW.empresa_id, 1)
    ON CONFLICT (empresa_id) DO UPDATE SET ultimo = r.ultimo + 1
    RETURNING ultimo INTO siguiente;
    INSERT INTO inv_registro_control VALUES (NEW.operacion_id, NEW.empresa_id, siguiente);
    RETURN NULL;
END;
$$;

CREATE CONSTRAINT TRIGGER inv_costos_numerar AFTER INSERT ON inv_costos_operacion
    DEFERRABLE INITIALLY DEFERRED FOR EACH ROW WHEN (NOT NEW.interno)
    EXECUTE FUNCTION inv_numerar_registro();

-- Carga del histórico: se recorre el kardex en orden y se omite lo ya valorizado.
DO $$
DECLARE
    o RECORD;
    s inv_costos_producto%ROWTYPE;
    factor NUMERIC;
    q NUMERIC;
    promedio NUMERIC;
    valor NUMERIC;
    es_interno BOOLEAN;
    origen VARCHAR(20);
BEGIN
    FOR o IN
        SELECT op.*, t.codigo AS tipo, r.tipo_recepcion, al.precio_anterior, al.precio_nuevo
        FROM inv_operaciones op
        JOIN inv_tipos_operacion t ON t.id = op.tipo_operacion_id
        LEFT JOIN inv_recepciones r ON op.tipo_referencia = 'RECEPCION' AND r.id = op.referencia_id
        LEFT JOIN LATERAL (SELECT precio_anterior, precio_nuevo FROM inv_ajuste_lineas
                           WHERE operacion_id = op.id LIMIT 1) al ON true
        WHERE op.activo AND NOT EXISTS (SELECT 1 FROM inv_costos_operacion c WHERE c.operacion_id = op.id)
        ORDER BY op.id
    LOOP
        INSERT INTO inv_costos_producto (empresa_id, producto_id, unidad_id)
        VALUES (o.empresa_id, o.producto_id, COALESCE(
                (SELECT unidad_base_id FROM inv_configuracion_producto
                 WHERE empresa_id = o.empresa_id AND producto_id = o.producto_id AND unidad_base_id IS NOT NULL),
                o.unidad_id))
        ON CONFLICT DO NOTHING;
        SELECT * INTO s FROM inv_costos_producto WHERE empresa_id = o.empresa_id AND producto_id = o.producto_id;

        factor := 1;
        IF o.unidad_id <> s.unidad_id THEN
            SELECT CASE WHEN (c.unidad_origen_id = o.unidad_id) = (c.tipo_operacion = 'MULTIPLICAR')
                        THEN c.factor_conversion ELSE 1.0000000000000000 / c.factor_conversion END
            INTO factor
            FROM inv_conversiones c
            WHERE c.empresa_id = o.empresa_id AND c.activo AND c.factor_conversion > 0
              AND (c.producto_id IS NULL OR c.producto_id = o.producto_id)
              AND ((c.unidad_origen_id = o.unidad_id AND c.unidad_destino_id = s.unidad_id)
                OR (c.unidad_origen_id = s.unidad_id AND c.unidad_destino_id = o.unidad_id))
            ORDER BY c.producto_id NULLS LAST, (c.unidad_origen_id = o.unidad_id) DESC
            LIMIT 1;
            IF factor IS NULL THEN
                factor := 1;
                RAISE NOTICE 'Operación % sin conversión a la unidad base: se valoriza 1 a 1', o.id;
            END IF;
        END IF;

        q := round(o.cantidad * factor, 10);
        promedio := CASE WHEN s.cantidad > 0 THEN round(s.importe / s.cantidad, 10) ELSE s.ultimo_costo END;
        es_interno := o.tipo IN ('SALIDA_TRANSFERENCIA', 'ENTRADA_TRANSFERENCIA', 'SALIDA_MOVIMIENTO',
                                 'ENTRADA_MOVIMIENTO', 'SALIDA_CONVERSION', 'ENTRADA_CONVERSION');
        origen := NULL;

        IF es_interno THEN
            valor := round(q * promedio, 10);
        ELSIF o.tipo = 'AJUSTE_INFORMATIVO' THEN
            origen := 'AJUSTE';
            valor := COALESCE(round((o.precio_nuevo - o.precio_anterior) * (SELECT COALESCE(SUM(cantidad), 0)
                    FROM inv_operaciones WHERE contenedor_id = o.contenedor_id AND activo AND id <= o.id), 10), 0);
            valor := GREATEST(valor, -s.importe);
            s.importe := s.importe + valor;
        ELSIF q > 0 THEN
            origen := CASE
                WHEN o.tipo = 'SALDO_INICIAL' THEN 'SALDO_INICIAL'
                WHEN o.tipo = 'INGRESO_PRODUCCION' OR o.tipo_recepcion = 'PRODUCCION' THEN 'PRODUCCION'
                WHEN o.tipo_recepcion = 'DEVOLUCION' THEN 'DEVOLUCION'
                WHEN o.tipo = 'RECEPCION' THEN 'COMPRA_LOCAL'
                ELSE 'AJUSTE' END;
            IF o.tipo IN ('RECEPCION', 'SALDO_INICIAL', 'INGRESO_PRODUCCION') THEN
                valor := round(o.cantidad * o.precio_unitario, 10);
            ELSE
                IF promedio = 0 THEN promedio := round(o.precio_unitario / factor, 10); END IF;
                valor := round(q * promedio, 10);
            END IF;
            s.cantidad := s.cantidad + q;
            s.importe := s.importe + valor;
        ELSE
            IF -q >= s.cantidad - 0.000001 THEN
                valor := -s.importe;
                s.cantidad := 0;
                s.importe := 0;
            ELSE
                valor := round(q * promedio, 10);
                s.cantidad := s.cantidad + q;
                s.importe := s.importe + valor;
            END IF;
        END IF;

        IF s.cantidad > 0 THEN
            s.ultimo_costo := round(s.importe / s.cantidad, 10);
        END IF;
        UPDATE inv_costos_producto SET cantidad = s.cantidad, importe = s.importe, ultimo_costo = s.ultimo_costo
        WHERE empresa_id = o.empresa_id AND producto_id = o.producto_id;

        INSERT INTO inv_costos_operacion VALUES (o.id, o.empresa_id, o.producto_id, o.bodega_id, s.unidad_id,
                (o.fecha_operacion AT TIME ZONE 'America/El_Salvador')::date, q,
                CASE WHEN q <> 0 THEN round(valor / q, 10) ELSE s.ultimo_costo END, valor,
                s.cantidad, s.importe, es_interno, origen,
                CASE WHEN q > 0 AND o.tipo = 'RECEPCION' THEN o.proveedor_id END, NULL, NULL);
    END LOOP;
END;
$$;
