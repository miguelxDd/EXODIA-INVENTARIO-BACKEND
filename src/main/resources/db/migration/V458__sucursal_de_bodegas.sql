-- Nulo significa casa matriz (bodega sin asignar).
ALTER TABLE inv_bodegas ADD COLUMN sucursal_id BIGINT;
CREATE INDEX ix_inv_bodegas_sucursal ON inv_bodegas (empresa_id, sucursal_id);

-- Proyección de las sucursales de Configuración; sin FK a inv_empresas porque un evento puede llegar antes.
CREATE TABLE inv_sucursales (
    empresa_id BIGINT NOT NULL,
    id BIGINT NOT NULL,
    codigo VARCHAR(10) NOT NULL,
    nombre VARCHAR(100) NOT NULL,
    es_casa_matriz BOOLEAN NOT NULL,
    estado VARCHAR(12) NOT NULL CHECK (estado IN ('ACTIVA', 'DESACTIVANDO', 'INACTIVA')),
    version BIGINT NOT NULL,
    sincronizada_en TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (empresa_id, id)
);

CREATE TABLE inv_inbox (
    consumidor VARCHAR(80) NOT NULL,
    evento_id UUID NOT NULL,
    recibido_en TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (consumidor, evento_id)
);
CREATE INDEX ix_inv_inbox_recibido ON inv_inbox (recibido_en);
