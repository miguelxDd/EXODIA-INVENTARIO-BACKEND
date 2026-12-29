-- Se repite en cada arranque (${flyway:timestamp}): mientras queden bodegas sin sucursal no se exige.
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM information_schema.columns
               WHERE table_schema = current_schema() AND table_name = 'inv_bodegas'
                 AND column_name = 'sucursal_id' AND is_nullable = 'YES') THEN
        IF EXISTS (SELECT 1 FROM inv_bodegas WHERE sucursal_id IS NULL) THEN
            RAISE WARNING 'Quedan bodegas sin sucursal: sucursal_id sigue opcional';
        ELSE
            ALTER TABLE inv_bodegas ALTER COLUMN sucursal_id SET NOT NULL;
        END IF;
    END IF;
END $$;
