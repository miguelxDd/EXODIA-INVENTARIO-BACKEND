-- Lo que la línea pidió al reservar, para reconocer una repetición con otra elección.
ALTER TABLE inv_reservas ADD COLUMN contenedor_solicitado_id BIGINT REFERENCES inv_contenedores(id);
ALTER TABLE inv_reservas ADD COLUMN lotes_solicitados VARCHAR(500);
