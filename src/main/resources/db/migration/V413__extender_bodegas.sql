-- V413: Extiende inv_bodegas con campos de capacidad, contacto y geolocalizacion

ALTER TABLE inv_bodegas
    ADD COLUMN IF NOT EXISTS latitud               NUMERIC(10, 7),
    ADD COLUMN IF NOT EXISTS longitud              NUMERIC(10, 7),
    ADD COLUMN IF NOT EXISTS map_provider          VARCHAR(20),
    ADD COLUMN IF NOT EXISTS map_place_id          VARCHAR(200),
    ADD COLUMN IF NOT EXISTS capacidad_area_m2     NUMERIC(12, 2),
    ADD COLUMN IF NOT EXISTS capacidad_volumen_m3  NUMERIC(12, 2),
    ADD COLUMN IF NOT EXISTS capacidad_peso_kg     NUMERIC(12, 2),
    ADD COLUMN IF NOT EXISTS muelles_carga         INTEGER,
    ADD COLUMN IF NOT EXISTS telefono              VARCHAR(30),
    ADD COLUMN IF NOT EXISTS email                VARCHAR(200),
    ADD COLUMN IF NOT EXISTS contacto_responsable  VARCHAR(200),
    ADD COLUMN IF NOT EXISTS horario_operacion     VARCHAR(200),
    ADD COLUMN IF NOT EXISTS regimen_temperatura   VARCHAR(20),
    ADD COLUMN IF NOT EXISTS tipo_operacion        VARCHAR(30);

COMMENT ON COLUMN inv_bodegas.latitud              IS 'Latitud geografica de la bodega (WGS84)';
COMMENT ON COLUMN inv_bodegas.longitud             IS 'Longitud geografica de la bodega (WGS84)';
COMMENT ON COLUMN inv_bodegas.map_provider         IS 'Proveedor de mapa: GOOGLE, OSM';
COMMENT ON COLUMN inv_bodegas.map_place_id         IS 'Place ID del proveedor de mapa';
COMMENT ON COLUMN inv_bodegas.capacidad_area_m2    IS 'Superficie disponible en metros cuadrados';
COMMENT ON COLUMN inv_bodegas.capacidad_volumen_m3 IS 'Volumen disponible en metros cubicos';
COMMENT ON COLUMN inv_bodegas.capacidad_peso_kg    IS 'Capacidad de carga en kilogramos';
COMMENT ON COLUMN inv_bodegas.muelles_carga        IS 'Numero de muelles o puertas de carga';
COMMENT ON COLUMN inv_bodegas.telefono             IS 'Telefono de contacto de la bodega';
COMMENT ON COLUMN inv_bodegas.email                IS 'Correo electronico de contacto';
COMMENT ON COLUMN inv_bodegas.contacto_responsable IS 'Nombre del responsable de la bodega';
COMMENT ON COLUMN inv_bodegas.horario_operacion    IS 'Horario de operacion en texto libre (ej: Lun-Vie 08:00-17:00)';
COMMENT ON COLUMN inv_bodegas.regimen_temperatura  IS 'SECO, REFRIGERADO, CONGELADO, CONTROLADO';
COMMENT ON COLUMN inv_bodegas.tipo_operacion       IS 'ALMACENAMIENTO, DISTRIBUCION, PRODUCCION, MIXTA';
