CREATE TABLE inv_nodos_estructura (
    id             BIGSERIAL PRIMARY KEY,
    empresa_id     BIGINT NOT NULL REFERENCES inv_empresas(id),
    bodega_id      BIGINT NOT NULL REFERENCES inv_bodegas(id),
    padre_id       BIGINT REFERENCES inv_nodos_estructura(id),
    tipo           VARCHAR(20) NOT NULL CHECK (tipo IN ('ZONA', 'PASILLO', 'ESTANTE', 'NIVEL')),
    segmento       VARCHAR(30) NOT NULL,
    codigo         VARCHAR(150) NOT NULL,
    nombre         VARCHAR(200) NOT NULL,
    codigo_barras  VARCHAR(160) NOT NULL,
    orden          INTEGER NOT NULL DEFAULT 0,
    creado_en      TIMESTAMPTZ NOT NULL DEFAULT now(),
    creado_por     BIGINT,
    modificado_en  TIMESTAMPTZ NOT NULL DEFAULT now(),
    modificado_por BIGINT,
    activo         BOOLEAN NOT NULL DEFAULT true,
    version        BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_nodos_bodega_codigo UNIQUE (bodega_id, codigo),
    CONSTRAINT uq_nodos_empresa_barras UNIQUE (empresa_id, codigo_barras)
);

CREATE INDEX idx_nodos_bodega_padre ON inv_nodos_estructura(bodega_id, padre_id);
CREATE INDEX idx_nodos_padre ON inv_nodos_estructura(padre_id);

ALTER TABLE inv_ubicaciones ADD COLUMN nodo_id BIGINT REFERENCES inv_nodos_estructura(id);
CREATE INDEX idx_ubicaciones_nodo ON inv_ubicaciones(nodo_id);

COMMENT ON TABLE inv_nodos_estructura IS 'Arbol fisico de la bodega: zona, pasillo, estante y nivel con codigo propio';
COMMENT ON COLUMN inv_nodos_estructura.segmento IS 'Parte propia del codigo, por ejemplo P03';
COMMENT ON COLUMN inv_nodos_estructura.codigo IS 'Codigo compuesto desde la raiz, por ejemplo Z01-P03-E02-N4, unico por bodega';
COMMENT ON COLUMN inv_nodos_estructura.codigo_barras IS 'Valor impreso en la etiqueta, unico por empresa';
COMMENT ON COLUMN inv_ubicaciones.nodo_id IS 'Nodo de la estructura del que cuelga; zona, pasillo, estante y nivel de texto se derivan de el';

-- Una ubicacion con ruta en texto cuelga del nodo mas profundo que la politica por defecto permite
-- (raiz: zona o pasillo; zona: pasillo o estante; pasillo: estante; estante: nivel). Los textos no se tocan.
DO $$
DECLARE
    u RECORD;
    tipos TEXT[] := ARRAY['ZONA', 'PASILLO', 'ESTANTE', 'NIVEL'];
    prefijos TEXT[] := ARRAY['Z', 'P', 'E', 'N'];
    i INT;
    valor TEXT;
    norma TEXT;
    segmento TEXT;
    tipo_padre TEXT;
    codigo_padre TEXT;
    codigo_nodo TEXT;
    id_padre BIGINT;
    id_nodo BIGINT;
    permitido BOOLEAN;
BEGIN
    FOR u IN
        SELECT ub.id, ub.bodega_id, b.empresa_id, b.codigo AS bodega_codigo,
               ub.zona, ub.pasillo, ub.estante, ub.nivel
        FROM inv_ubicaciones ub
        JOIN inv_bodegas b ON b.id = ub.bodega_id
        WHERE COALESCE(btrim(ub.zona), '') <> '' OR COALESCE(btrim(ub.pasillo), '') <> ''
           OR COALESCE(btrim(ub.estante), '') <> '' OR COALESCE(btrim(ub.nivel), '') <> ''
        ORDER BY ub.id
    LOOP
        id_padre := NULL; tipo_padre := NULL; codigo_padre := NULL;
        FOR i IN 1..4 LOOP
            valor := btrim(CASE i WHEN 1 THEN u.zona WHEN 2 THEN u.pasillo WHEN 3 THEN u.estante ELSE u.nivel END);
            CONTINUE WHEN valor IS NULL OR valor = '';
            norma := upper(regexp_replace(valor, '[^A-Za-z0-9]', '', 'g'));
            CONTINUE WHEN norma = '';
            permitido := (tipo_padre IS NULL AND tipos[i] IN ('ZONA', 'PASILLO'))
                OR (tipo_padre = 'ZONA' AND tipos[i] IN ('PASILLO', 'ESTANTE'))
                OR (tipo_padre = 'PASILLO' AND tipos[i] = 'ESTANTE')
                OR (tipo_padre = 'ESTANTE' AND tipos[i] = 'NIVEL');
            EXIT WHEN NOT permitido;
            IF length(norma) > length(prefijos[i]) AND left(norma, length(prefijos[i])) = prefijos[i] THEN
                segmento := left(norma, 20);
            ELSE
                segmento := left(prefijos[i] || norma, 20);
            END IF;
            codigo_nodo := CASE WHEN codigo_padre IS NULL THEN segmento ELSE codigo_padre || '-' || segmento END;
            SELECT id INTO id_nodo FROM inv_nodos_estructura WHERE bodega_id = u.bodega_id AND codigo = codigo_nodo;
            IF id_nodo IS NULL THEN
                INSERT INTO inv_nodos_estructura (empresa_id, bodega_id, padre_id, tipo, segmento, codigo, nombre, codigo_barras)
                VALUES (u.empresa_id, u.bodega_id, id_padre, tipos[i], segmento, codigo_nodo,
                        left(valor, 200), u.bodega_codigo || '-' || codigo_nodo)
                RETURNING id INTO id_nodo;
            END IF;
            id_padre := id_nodo; tipo_padre := tipos[i]; codigo_padre := codigo_nodo; id_nodo := NULL;
        END LOOP;
        IF id_padre IS NOT NULL THEN
            UPDATE inv_ubicaciones SET nodo_id = id_padre WHERE id = u.id;
        END IF;
    END LOOP;
END $$;
