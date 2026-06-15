-- V414: Extiende inv_ubicaciones con layout fisico, dimensiones y permisos

ALTER TABLE inv_ubicaciones
    ADD COLUMN IF NOT EXISTS zona               VARCHAR(30),
    ADD COLUMN IF NOT EXISTS subzona            VARCHAR(30),
    ADD COLUMN IF NOT EXISTS pasillo            VARCHAR(20),
    ADD COLUMN IF NOT EXISTS estante            VARCHAR(20),
    ADD COLUMN IF NOT EXISTS nivel              VARCHAR(20),
    ADD COLUMN IF NOT EXISTS posicion           VARCHAR(20),
    ADD COLUMN IF NOT EXISTS tipo_zona          VARCHAR(30),
    ADD COLUMN IF NOT EXISTS ambiente           VARCHAR(20),
    ADD COLUMN IF NOT EXISTS ancho_cm           NUMERIC(10, 2),
    ADD COLUMN IF NOT EXISTS alto_cm            NUMERIC(10, 2),
    ADD COLUMN IF NOT EXISTS profundidad_cm     NUMERIC(10, 2),
    ADD COLUMN IF NOT EXISTS volumen_maximo_m3  NUMERIC(12, 2),
    ADD COLUMN IF NOT EXISTS peso_maximo_kg     NUMERIC(12, 2),
    ADD COLUMN IF NOT EXISTS permite_picking    BOOLEAN NOT NULL DEFAULT true,
    ADD COLUMN IF NOT EXISTS permite_reserva    BOOLEAN NOT NULL DEFAULT true,
    ADD COLUMN IF NOT EXISTS permite_cuarentena BOOLEAN NOT NULL DEFAULT false;

COMMENT ON COLUMN inv_ubicaciones.zona               IS 'Zona de almacenamiento (ej: A, B, FRIO)';
COMMENT ON COLUMN inv_ubicaciones.subzona            IS 'Subzona dentro de la zona';
COMMENT ON COLUMN inv_ubicaciones.pasillo            IS 'Identificador de pasillo (ej: 01, 02)';
COMMENT ON COLUMN inv_ubicaciones.estante            IS 'Identificador de estante (ej: 01, 02)';
COMMENT ON COLUMN inv_ubicaciones.nivel              IS 'Nivel o piso del estante (ej: 1, 2, 3)';
COMMENT ON COLUMN inv_ubicaciones.posicion           IS 'Posicion en el nivel (ej: 01, 02)';
COMMENT ON COLUMN inv_ubicaciones.tipo_zona          IS 'GENERAL, PICKING, RESERVA, CUARENTENA, DEVOLUCIONES, RECIBO, DESPACHO, MERMA, BULK';
COMMENT ON COLUMN inv_ubicaciones.ambiente           IS 'SECO, REFRIGERADO, CONGELADO, CONTROLADO';
COMMENT ON COLUMN inv_ubicaciones.ancho_cm           IS 'Ancho fisico del hueco en centimetros';
COMMENT ON COLUMN inv_ubicaciones.alto_cm            IS 'Alto fisico del hueco en centimetros';
COMMENT ON COLUMN inv_ubicaciones.profundidad_cm     IS 'Profundidad fisica del hueco en centimetros';
COMMENT ON COLUMN inv_ubicaciones.volumen_maximo_m3  IS 'Volumen maximo admisible en metros cubicos';
COMMENT ON COLUMN inv_ubicaciones.peso_maximo_kg     IS 'Peso maximo admisible en kilogramos';
COMMENT ON COLUMN inv_ubicaciones.permite_picking    IS 'Indica si la ubicacion admite operaciones de picking';
COMMENT ON COLUMN inv_ubicaciones.permite_reserva    IS 'Indica si la ubicacion admite reservas de inventario';
COMMENT ON COLUMN inv_ubicaciones.permite_cuarentena IS 'Indica si la ubicacion puede alojar stock en cuarentena';
