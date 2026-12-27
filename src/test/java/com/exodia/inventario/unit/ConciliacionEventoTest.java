package com.exodia.inventario.unit;

import com.exodia.inventario.aplicacion.consulta.conciliacion.ReglaCuadre;
import com.exodia.inventario.aplicacion.consulta.impl.ConciliacionServiceImpl;
import com.exodia.inventario.infraestructura.integracion.EventosNotificaciones;
import com.exodia.inventario.infraestructura.integracion.FichasProducto;
import com.exodia.inventario.infraestructura.integracion.OutboxService;
import com.exodia.inventario.infraestructura.integracion.ProductoAdapter;
import com.exodia.inventario.interfaz.dto.response.ConciliacionResponse;
import com.exodia.mensajeria.EventoIntegracion;
import com.exodia.mensajeria.outbox.OutboxEventos;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

@Tag("unit")
class ConciliacionEventoTest {

    @Test
    void publicaLosDatosQueEsperaNotificaciones() {
        var diferencia = new ConciliacionResponse.Diferencia("R1", 1, "Lote", 4L, "10", "8", "No coincide");
        var regla = mock(ReglaCuadre.class);
        when(regla.codigo()).thenReturn("R1");
        when(regla.evaluar(eq(3L), anyInt())).thenReturn(List.of(diferencia));
        var outbox = mock(OutboxEventos.class);
        var servicio = new ConciliacionServiceImpl(List.of(regla), mock(OutboxService.class),
                new EventosNotificaciones(outbox, mock(FichasProducto.class), mock(ProductoAdapter.class)),
                mock(JdbcTemplate.class));

        servicio.conciliarYRegistrar(3L);

        var evento = ArgumentCaptor.forClass(EventoIntegracion.class);
        verify(outbox).guardar(evento.capture());
        assertEquals("inventario.conciliacion.diferencia", evento.getValue().tipo());
        assertEquals(3L, evento.getValue().empresaId());
        assertEquals(Set.of("totalDiferencias", "diferencias"), evento.getValue().datos().keySet());
        assertEquals(1, evento.getValue().datos().get("totalDiferencias"));
        assertEquals(List.of(diferencia), evento.getValue().datos().get("diferencias"));
    }
}
