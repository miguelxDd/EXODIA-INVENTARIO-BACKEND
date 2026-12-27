ALTER TABLE inv_empresas
    ADD COLUMN prefijo_gs1 VARCHAR(11),
    ADD COLUMN digito_extension_sscc SMALLINT NOT NULL DEFAULT 0,
    ADD CONSTRAINT ck_empresa_prefijo_gs1 CHECK (prefijo_gs1 IS NULL OR prefijo_gs1 ~ '^[0-9]{7,11}$'),
    ADD CONSTRAINT ck_empresa_extension_sscc CHECK (digito_extension_sscc BETWEEN 0 AND 9);

ALTER TABLE inv_contenedores
    ADD COLUMN sscc CHAR(18),
    ADD CONSTRAINT ck_contenedor_sscc CHECK (sscc ~ '^[0-9]{18}$');

CREATE UNIQUE INDEX uq_contenedor_sscc ON inv_contenedores (empresa_id, sscc) WHERE sscc IS NOT NULL;

CREATE TABLE inv_secuencias_sscc (
    empresa_id BIGINT PRIMARY KEY REFERENCES inv_empresas(id),
    siguiente  BIGINT NOT NULL CHECK (siguiente > 0)
);

ALTER TABLE inv_configuracion_empresa ADD COLUMN qr_como_enlace BOOLEAN NOT NULL DEFAULT false;

-- La fila de configuración se crea al usarla: las empresas que ya existen la necesitan ahora para quedarse sin enlace.
INSERT INTO inv_configuracion_empresa (empresa_id)
SELECT id FROM inv_empresas
ON CONFLICT (empresa_id) DO NOTHING;

ALTER TABLE inv_configuracion_empresa ALTER COLUMN qr_como_enlace SET DEFAULT true;
