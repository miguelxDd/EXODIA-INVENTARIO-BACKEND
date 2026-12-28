ALTER TABLE inv_contenedores ADD COLUMN pais_origen_codigo VARCHAR(2) CHECK (pais_origen_codigo ~ '^[A-Z]{2}$');
