package com.exodia.inventario.unit.aplicacion.consulta;

import com.exodia.inventario.aplicacion.consulta.impl.ReporteInventarioServiceImpl;
import com.exodia.inventario.domain.modelo.catalogo.Bodega;
import com.exodia.inventario.domain.modelo.catalogo.Empresa;
import com.exodia.inventario.domain.modelo.catalogo.EstadoContenedor;
import com.exodia.inventario.domain.modelo.catalogo.TipoOperacion;
import com.exodia.inventario.domain.modelo.catalogo.Ubicacion;
import com.exodia.inventario.domain.modelo.catalogo.Unidad;
import com.exodia.inventario.domain.modelo.contenedor.Contenedor;
import com.exodia.inventario.domain.modelo.contenedor.Operacion;
import com.exodia.inventario.interfaz.dto.response.AuxiliarInventarioResponse;
import com.exodia.inventario.interfaz.dto.response.ValorizacionActualResponse;
import com.exodia.inventario.repository.contenedor.OperacionRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.when;

@Tag("unit")
@ExtendWith(MockitoExtension.class)
class ReporteInventarioServiceTest {

    @Mock private OperacionRepository operacionRepository;
    @Mock private com.exodia.inventario.repository.costeo.ExistenciasFechaRepository existencias;
    @Mock private com.exodia.inventario.aplicacion.comando.costeo.RelojInventario reloj;
    @Mock private com.exodia.inventario.repository.costeo.LibroCostoRepository libro;
    @Mock private com.exodia.inventario.aplicacion.consulta.DocumentosDeReferencia documentos;
    @Mock private com.exodia.inventario.aplicacion.consulta.RutasLegibles rutas;

    @Mock private com.exodia.inventario.aplicacion.acceso.AlcanceBodegas alcanceBodegas;
    @InjectMocks
    private ReporteInventarioServiceImpl reporteInventarioService;

    @Test
    void deberiaGenerarAuxiliarInventarioConSaldosAcumulados() {
        OffsetDateTime fechaDesde = OffsetDateTime.parse("2026-03-01T00:00:00Z");
        OffsetDateTime fechaHasta = OffsetDateTime.parse("2026-03-31T23:59:59Z");
        when(alcanceBodegas.pedida(1L, 10L, null)).thenReturn(java.util.Set.of(10L));

        when(operacionRepository.obtenerAcumuladoCantidadAntesDe(1L, 100L, false, java.util.Set.of(10L), fechaDesde))
                .thenReturn(new BigDecimal("5"));
        when(operacionRepository.obtenerAcumuladoValorAntesDe(1L, 100L, false, java.util.Set.of(10L), fechaDesde))
                .thenReturn(new BigDecimal("25"));
        when(operacionRepository.findAuxiliarInventario(1L, 100L, false, java.util.Set.of(10L), fechaDesde, fechaHasta))
                .thenReturn(List.of(
                        crearOperacion(1L, new BigDecimal("3"), new BigDecimal("5"),
                                "RECEPCION", OffsetDateTime.parse("2026-03-05T10:00:00Z")),
                        crearOperacion(2L, new BigDecimal("-2"), new BigDecimal("5"),
                                "PICKING", OffsetDateTime.parse("2026-03-07T10:00:00Z"))));

        AuxiliarInventarioResponse response = reporteInventarioService.generarAuxiliarInventario(
                1L, 100L, 10L, null, fechaDesde, fechaHasta);

        assertNotNull(response);
        assertEquals(new BigDecimal("5"), response.saldoInicialCantidad());
        assertEquals(new BigDecimal("25"), response.saldoInicialValor());
        assertEquals(new BigDecimal("3"), response.totalEntradas());
        assertEquals(new BigDecimal("2"), response.totalSalidas());
        assertEquals(new BigDecimal("6"), response.saldoFinalCantidad());
        assertEquals(new BigDecimal("30"), response.saldoFinalValor());
        assertEquals(2, response.movimientos().size());
        assertEquals(new BigDecimal("8"), response.movimientos().get(0).saldoCantidad());
        assertEquals(new BigDecimal("40"), response.movimientos().get(0).saldoValor());
    }

    @Test
    void deberiaConstruirValorizacionActual() {
        when(alcanceBodegas.pedida(1L, 10L, null)).thenReturn(java.util.Set.of(10L));
        when(reloj.hoy()).thenReturn(java.time.LocalDate.of(2026, 3, 31));
        when(existencias.porBodega(1L, java.time.LocalDate.of(2026, 3, 31), java.util.Set.of(10L), 100L,
                new com.exodia.inventario.repository.projection.TramoConsulta(20, 0))).thenReturn(List.of(
                new com.exodia.inventario.repository.projection.ExistenciaCorte(100L, 10L, 1L,
                        new BigDecimal("12"), new BigDecimal("4.50"), BigDecimal.ZERO)));

        List<ValorizacionActualResponse> response = reporteInventarioService.valorizacionPaginada(1L, 10L, null, 100L,
                        org.springframework.data.domain.PageRequest.of(0, 20)).contenido();

        assertEquals(1, response.size());
        assertEquals(new BigDecimal("12"), response.get(0).cantidadStock());
        assertEquals(new BigDecimal("4.50"), response.get(0).costoUnitario());
        assertEquals(new BigDecimal("54.00"), response.get(0).costoTotal());
    }

    private Operacion crearOperacion(Long id,
                                     BigDecimal cantidad,
                                     BigDecimal precioUnitario,
                                     String tipoOperacionCodigo,
                                     OffsetDateTime fechaOperacion) {
        Empresa empresa = Empresa.builder().codigo("EMP1").nombre("Empresa").build();
        empresa.setId(1L);

        Bodega bodega = Bodega.builder().empresa(empresa).codigo("BOD1").nombre("Bodega").build();
        bodega.setId(10L);

        Unidad unidad = Unidad.builder().empresa(empresa).nombre("Unidad").abreviatura("UND").build();
        unidad.setId(1L);

        Ubicacion ubicacion = Ubicacion.builder().bodega(bodega).codigo("A-01").nombre("UBI1").build();
        ubicacion.setId(1L);

        EstadoContenedor estado = EstadoContenedor.builder()
                .codigo("DISPONIBLE")
                .nombre("Disponible")
                .build();
        estado.setId(1L);

        Contenedor contenedor = Contenedor.builder()
                .empresa(empresa)
                .bodega(bodega)
                .ubicacion(ubicacion)
                .unidad(unidad)
                .productoId(100L)
                .codigoBarras("INV0001")
                .precioUnitario(precioUnitario)
                .estado(estado)
                .build();
        contenedor.setId(1000L);

        TipoOperacion tipoOperacion = TipoOperacion.builder()
                .codigo(tipoOperacionCodigo)
                .nombre(tipoOperacionCodigo)
                .signo((short) cantidad.signum())
                .build();

        Operacion operacion = Operacion.builder()
                .empresa(empresa)
                .contenedor(contenedor)
                .codigoBarras(contenedor.getCodigoBarras())
                .productoId(100L)
                .bodega(bodega)
                .ubicacion(ubicacion)
                .unidad(unidad)
                .tipoOperacion(tipoOperacion)
                .cantidad(cantidad)
                .precioUnitario(precioUnitario)
                .fechaOperacion(fechaOperacion)
                .comentarios("Prueba")
                .build();
        operacion.setId(id);
        return operacion;
    }
}
