ALTER TABLE inv_unidades
    ADD COLUMN magnitud VARCHAR(12) NOT NULL DEFAULT 'OTRA',
    ADD COLUMN factor_referencia NUMERIC(24,12),
    ADD COLUMN decimales SMALLINT NOT NULL DEFAULT 6,
    ADD COLUMN version_catalogo BIGINT,
    ADD CONSTRAINT ck_unidades_magnitud
        CHECK (magnitud IN ('CONTEO', 'MASA', 'VOLUMEN', 'LONGITUD', 'AREA', 'OTRA')),
    ADD CONSTRAINT ck_unidades_factor
        CHECK ((magnitud = 'OTRA' AND factor_referencia IS NULL)
            OR (magnitud <> 'OTRA' AND factor_referencia IS NOT NULL AND factor_referencia > 0)),
    ADD CONSTRAINT ck_unidades_decimales CHECK (decimales BETWEEN 0 AND 6);
