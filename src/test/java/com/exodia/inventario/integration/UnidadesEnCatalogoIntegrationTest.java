package com.exodia.inventario.integration;

import com.exodia.inventario.domain.enums.Magnitud;
import com.exodia.inventario.domain.vo.DatosUnidad;
import com.exodia.inventario.domain.vo.MedidaUnidad;
import com.exodia.inventario.infraestructura.integracion.UnidadCatalogoAdapter;
import com.exodia.sesion.cliente.FalloRemoto;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@Tag("integration")
@TestPropertySource(properties = "inventario.unidades.administracion=catalogo")
class UnidadesEnCatalogoIntegrationTest extends EscenarioCoberturaBase {

    private static final AtomicLong IDS = new AtomicLong(80_000);

    @MockitoBean
    private UnidadCatalogoAdapter unidadesDeCatalogo;

    @Override
    protected long empresaDelEscenario() {
        return 7204L;
    }

    /** Aquí las unidades solo existen en Catálogo hasta que un movimiento las nombra. */
    @Override
    protected long crearUnidad(String prefijo) {
        long id = IDS.incrementAndGet();
        when(unidadesDeCatalogo.buscar(anyLong(), eq(id))).thenReturn(Optional.of(new DatosUnidad(
                prefijo + id, "Unidad " + id, "u", new MedidaUnidad(Magnitud.CONTEO, BigDecimal.ONE), 0, true, 1, null)));
        return id;
    }

    @Test
    void noSeAdministranAqui() throws Exception {
        enviar(post("/api/v1/unidades"), "{\"codigo\": \"X\", \"nombre\": \"X\"}", 409);
    }

    @Test
    void unaUnidadDesconocidaSeTraeDeCatalogo() throws Exception {
        long contenedor = recibir(nuevoProducto(), unidad, ubicacion, 4);

        assertStock(contenedor, 4);
        assertEquals("CONTEO", obtener("/api/v1/unidades/" + unidad).get("magnitud").asText());
    }

    @Test
    void siCatalogoNoRespondeNoSeRecibe() throws Exception {
        long caida = IDS.incrementAndGet();
        when(unidadesDeCatalogo.buscar(anyLong(), eq(caida))).thenThrow(new FalloRemoto(503, null, null, "prueba-0001"));

        enviar(post("/api/v1/recepciones"), """
                {"bodegaId": %d, "tipoRecepcion": "MANUAL", "lineas": [{"productoId": %d, "unidadId": %d,
                 "ubicacionId": %d, "cantidad": 1, "precioUnitario": 1}]}
                """.formatted(bodega, nuevoProducto(), caida, ubicacion), 503);
    }
}
