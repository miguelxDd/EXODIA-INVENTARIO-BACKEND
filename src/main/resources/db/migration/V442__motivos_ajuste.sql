CREATE TABLE inv_motivos_ajuste (
    id             BIGSERIAL PRIMARY KEY,
    empresa_id     BIGINT NOT NULL REFERENCES inv_empresas(id),
    codigo         VARCHAR(30) NOT NULL,
    nombre         VARCHAR(100) NOT NULL,
    descripcion    VARCHAR(500),
    creado_en      TIMESTAMPTZ NOT NULL DEFAULT now(),
    creado_por     BIGINT,
    modificado_en  TIMESTAMPTZ NOT NULL DEFAULT now(),
    modificado_por BIGINT,
    activo         BOOLEAN NOT NULL DEFAULT true,
    version        BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_motivos_ajuste_empresa_codigo UNIQUE (empresa_id, codigo)
);

ALTER TABLE inv_ajustes ADD COLUMN motivo_ajuste_id BIGINT REFERENCES inv_motivos_ajuste(id);
