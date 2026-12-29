ALTER TABLE inv_configuracion_empresa
    ADD COLUMN ajuste_aprobacion VARCHAR(20) NOT NULL DEFAULT 'NUNCA'
        CONSTRAINT ck_config_ajuste_aprobacion CHECK (ajuste_aprobacion IN ('NUNCA', 'SIEMPRE', 'SOBRE_UMBRAL')),
    ADD COLUMN ajuste_umbral_unidades NUMERIC(18,6) CHECK (ajuste_umbral_unidades >= 0),
    ADD COLUMN ajuste_umbral_valor NUMERIC(18,6) CHECK (ajuste_umbral_valor >= 0);

ALTER TABLE inv_ajustes
    ADD COLUMN solicitado_por BIGINT,
    ADD COLUMN resuelto_por BIGINT,
    ADD COLUMN resuelto_en TIMESTAMPTZ,
    ADD COLUMN motivo_rechazo VARCHAR(500),
    ADD CONSTRAINT ck_ajustes_estado CHECK (estado IN ('PENDIENTE', 'APLICADO', 'RECHAZADO'));
