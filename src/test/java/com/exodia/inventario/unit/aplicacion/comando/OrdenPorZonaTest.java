package com.exodia.inventario.unit.aplicacion.comando;

import com.exodia.inventario.aplicacion.comando.almacen.CatalogoTiposAlmacen;
import com.exodia.inventario.aplicacion.comando.salida.OrdenPorZona;
import com.exodia.inventario.domain.enums.PrioridadZona;
import com.exodia.inventario.domain.enums.TipoZona;
import com.exodia.inventario.domain.modelo.catalogo.Ubicacion;
import com.exodia.inventario.domain.modelo.contenedor.Contenedor;
import com.exodia.inventario.domain.politica.almacen.MatrizZonas;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@Tag("unit")
class OrdenPorZonaTest {

    private final CatalogoTiposAlmacen catalogo = mock(CatalogoTiposAlmacen.class);
    private final OrdenPorZona orden = new OrdenPorZona(catalogo, new MatrizZonas());
    private final Contenedor reservaQueVenceAntes = contenedor(TipoZona.RESERVA, 10);
    private final Contenedor pickingQueVenceDespues = contenedor(TipoZona.PICKING, 20);
    private final Contenedor generalIgual = contenedor(null, 30);
    private final Contenedor pickingIgual = contenedor(TipoZona.PICKING, 30);
    private final List<Contenedor> fefo = List.of(reservaQueVenceAntes, pickingQueVenceDespues, generalIgual, pickingIgual);

    private static Contenedor contenedor(TipoZona zona, int dias) {
        return Contenedor.builder().ubicacion(Ubicacion.builder().tipoZona(zona).build())
                .fechaVencimiento(LocalDate.of(2027, 1, 1).plusDays(dias)).build();
    }

    @Test
    void porDefectoMandaElVencimientoYLaZonaDesempata() {
        when(catalogo.prioridadZona(1L)).thenReturn(PrioridadZona.DESEMPATE);

        assertEquals(List.of(reservaQueVenceAntes, pickingQueVenceDespues, pickingIgual, generalIgual),
                orden.ordenar(1L, fefo, Function.identity(), "FEFO"));
        assertEquals(fefo, orden.ordenar(1L, fefo, Function.identity(), "FIFO"));
    }

    @Test
    void laEmpresaPuedeAnteponerLaZona() {
        when(catalogo.prioridadZona(1L)).thenReturn(PrioridadZona.ZONA_PRIMERO);

        assertEquals(List.of(pickingQueVenceDespues, pickingIgual, generalIgual, reservaQueVenceAntes),
                orden.ordenar(1L, fefo, Function.identity(), "FEFO"));
    }
}
