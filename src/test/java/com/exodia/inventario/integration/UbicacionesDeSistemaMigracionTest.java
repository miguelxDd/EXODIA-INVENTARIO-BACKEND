package com.exodia.inventario.integration;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Tag("integration")
class UbicacionesDeSistemaMigracionTest extends EscenarioCoberturaBase {

    @Override
    protected long empresaDelEscenario() {
        return 7120L;
    }

    @Test
    void completaLasBodegasViejasYSePuedeRepetir() throws Exception {
        long vieja = crearBodega();
        jdbc.update("UPDATE inv_bodegas SET ubicacion_standby_id = NULL WHERE id = ?", vieja);
        jdbc.update("DELETE FROM inv_ubicaciones WHERE bodega_id = ? AND tipo_ubicacion IN ('STANDBY','TEMPORAL')", vieja);
        String sql = new ClassPathResource("db/migration/V463__ubicaciones_de_sistema_en_todas_las_bodegas.sql")
                .getContentAsString(StandardCharsets.UTF_8);

        jdbc.execute(sql);
        jdbc.execute(sql);

        assertEquals(2, jdbc.queryForObject("SELECT COUNT(*) FROM inv_ubicaciones WHERE bodega_id = ? "
                + "AND tipo_ubicacion IN ('STANDBY','TEMPORAL')", Integer.class, vieja));
        assertTrue(obtener("/api/v1/bodegas/" + vieja).get("ubicacionStandbyId").asLong() > 0);
    }
}
