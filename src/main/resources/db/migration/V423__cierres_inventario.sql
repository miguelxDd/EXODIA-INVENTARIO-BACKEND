CREATE TABLE inv_cierres (
    id           BIGSERIAL PRIMARY KEY,
    empresa_id   BIGINT NOT NULL REFERENCES inv_empresas(id),
    ejercicio    INTEGER NOT NULL,
    fecha_corte  DATE NOT NULL,
    comentarios  TEXT,
    creado_en    TIMESTAMPTZ NOT NULL DEFAULT now(),
    creado_por   BIGINT,
    CONSTRAINT uq_cierre_ejercicio UNIQUE (empresa_id, ejercicio)
);

CREATE TABLE inv_cierre_conteos (
    cierre_id BIGINT NOT NULL REFERENCES inv_cierres(id),
    conteo_id BIGINT NOT NULL UNIQUE REFERENCES inv_conteos_fisicos(id),
    PRIMARY KEY (cierre_id, conteo_id)
);

CREATE TABLE inv_cierre_lineas (
    id                 BIGSERIAL PRIMARY KEY,
    cierre_id          BIGINT NOT NULL REFERENCES inv_cierres(id),
    producto_id        BIGINT NOT NULL,
    bodega_id          BIGINT REFERENCES inv_bodegas(id),
    unidad_id          BIGINT NOT NULL REFERENCES inv_unidades(id),
    cantidad           NUMERIC(28,10) NOT NULL,
    cantidad_kardex    NUMERIC(28,10) NOT NULL,
    diferencia         NUMERIC(28,10) NOT NULL,
    costo_unitario     NUMERIC(28,10) NOT NULL,
    importe_diferencia NUMERIC(28,10) NOT NULL,
    motivo             TEXT
);

CREATE INDEX idx_cierre_lineas_cierre ON inv_cierre_lineas(cierre_id, producto_id);

CREATE TRIGGER inv_cierre_lineas_solo_insercion BEFORE UPDATE OR DELETE ON inv_cierre_lineas
    FOR EACH ROW EXECUTE FUNCTION inv_kardex_solo_insercion();
