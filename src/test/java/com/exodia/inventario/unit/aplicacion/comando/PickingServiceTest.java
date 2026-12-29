package com.exodia.inventario.unit.aplicacion.comando;

import com.exodia.inventario.aplicacion.comando.BarcodeService;
import com.exodia.inventario.aplicacion.comando.ConfiguracionEmpresaService;
import com.exodia.inventario.aplicacion.comando.OperacionService;
import com.exodia.inventario.aplicacion.comando.impl.PickingServiceImpl;
import com.exodia.inventario.aplicacion.consulta.StockQueryService;
import com.exodia.inventario.domain.modelo.catalogo.*;
import com.exodia.inventario.domain.modelo.contenedor.Contenedor;
import com.exodia.inventario.domain.modelo.extension.ConfiguracionEmpresa;
import com.exodia.inventario.domain.modelo.picking.OrdenPicking;
import com.exodia.inventario.domain.modelo.picking.PickingLinea;
import com.exodia.inventario.domain.servicio.PoliticaFEFO;
import com.exodia.inventario.domain.politica.PoliticaDeduccionStock;
import com.exodia.inventario.exception.EntidadNoEncontradaException;
import com.exodia.inventario.exception.OperacionInvalidaException;
import com.exodia.inventario.interfaz.dto.request.CrearOrdenPickingRequest;
import com.exodia.inventario.interfaz.dto.request.PickingLineaRequest;
import com.exodia.inventario.interfaz.dto.response.OrdenPickingResponse;
import com.exodia.inventario.interfaz.mapper.PickingMapper;
import com.exodia.inventario.repository.catalogo.BodegaRepository;
import com.exodia.inventario.repository.catalogo.EmpresaRepository;
import com.exodia.inventario.repository.catalogo.UnidadRepository;
import com.exodia.inventario.repository.contenedor.ContenedorRepository;
import com.exodia.inventario.repository.picking.OrdenPickingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@Tag("unit")
@ExtendWith(MockitoExtension.class)
class PickingServiceTest {

    @Mock private OrdenPickingRepository ordenPickingRepository;
    @Mock private EmpresaRepository empresaRepository;
    @Mock private BodegaRepository bodegaRepository;
    @Mock private UnidadRepository unidadRepository;
    @Mock private ContenedorRepository contenedorRepository;
    @Mock private OperacionService operacionService;
    @Mock private StockQueryService stockQueryService;
    @Mock private BarcodeService barcodeService;
    @Mock private ConfiguracionEmpresaService configuracionEmpresaService;
    @Mock private PoliticaFEFO politicaFEFO;
    @Mock private PoliticaDeduccionStock politicaDeduccionStock;
    @Mock private PickingMapper pickingMapper;
    @Mock private ApplicationEventPublisher eventPublisher;

    @org.mockito.Mock
    private com.exodia.inventario.infraestructura.integracion.ProductoAdapter productoAdapter;

    @org.mockito.Spy
    private com.exodia.inventario.aplicacion.comando.salida.ReservasDeReferencia reservas =
            new com.exodia.inventario.aplicacion.comando.salida.ReservasDeReferencia(
                    org.mockito.Mockito.mock(com.exodia.inventario.repository.contenedor.ReservaRepository.class));
    @org.mockito.Spy
    private com.exodia.inventario.aplicacion.comando.salida.FiltroVendible filtroVendible = FiltrosDePrueba.vendible();

    @Mock private com.exodia.inventario.aplicacion.comando.costeo.CosteoService costeo;
    @Mock private com.exodia.inventario.aplicacion.comando.salida.ValidadorVentaPicking validadorVenta;
    @Mock private com.exodia.inventario.aplicacion.consulta.Rotulos rotulos;

        @Mock private com.exodia.inventario.aplicacion.comando.unidad.LocalizadorUnidad unidades;
    @Mock private com.exodia.inventario.aplicacion.comando.unidad.BloqueoProducto bloqueoProducto;
    @org.mockito.Spy private com.exodia.inventario.aplicacion.comando.salida.OrdenPorZona ordenPorZona = FiltrosDePrueba.sinZonas();
    @Mock private com.exodia.inventario.aplicacion.acceso.AlcanceBodegas alcanceBodegas;
    @InjectMocks
    private PickingServiceImpl pickingService;

    private Empresa empresa;
    private Bodega bodega;

    @BeforeEach
    void setUp() {
        org.mockito.Mockito.lenient().when(unidades.buscar(org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any())).thenAnswer(i -> unidadRepository.findById(i.getArgument(1)));
        org.springframework.test.util.ReflectionTestUtils.setField(pickingService, "surtidor",
                new com.exodia.inventario.aplicacion.comando.salida.SurtidorPicking(
                        filtroVendible, stockQueryService, politicaDeduccionStock, operacionService, rotulos));
        empresa = Empresa.builder().codigo("EMP1").nombre("Test").build();
        empresa.setId(1L);

        bodega = Bodega.builder().empresa(empresa).codigo("BOD1").nombre("Bodega").build();
        bodega.setId(1L);
        bodega.setActivo(true);
    }

    @Test
    void deberiaCrearOrdenPicking() {
        Unidad unidad = Unidad.builder().empresa(empresa).nombre("UND").abreviatura("UND").build();
        unidad.setId(1L);
        unidad.setActivo(true);

        PickingLineaRequest lineaReq = new PickingLineaRequest(100L, 1L, new BigDecimal("5"), null);
        CrearOrdenPickingRequest request = new CrearOrdenPickingRequest(
                1L, com.exodia.inventario.domain.enums.TipoPicking.GENERAL,
                null, null, "Test", List.of(lineaReq));

        when(empresaRepository.findById(1L)).thenReturn(Optional.of(empresa));
        when(bodegaRepository.findById(1L)).thenReturn(Optional.of(bodega));
        when(barcodeService.generarBarcode(1L, "PKG")).thenReturn("PKG00000001");
        when(unidadRepository.findById(1L)).thenReturn(Optional.of(unidad));
        when(ordenPickingRepository.save(any(OrdenPicking.class))).thenAnswer(inv -> {
            OrdenPicking o = inv.getArgument(0);
            o.setId(1L);
            return o;
        });
        when(pickingMapper.toResponse(any(OrdenPicking.class)))
                .thenReturn(new OrdenPickingResponse(1L, "PKG00000001", 1L, "GENERAL",
                        null, null, "PENDIENTE", null, "Test", List.of(), null, null));

        OrdenPickingResponse response = pickingService.crear(1L, request);

        assertNotNull(response);
        assertEquals("PENDIENTE", response.estado());
    }

    @Test
    void deberiaFallarAlCancelarOrdenNoEnPendiente() {
        OrdenPicking orden = OrdenPicking.builder()
                .empresa(empresa).bodega(bodega).estado("COMPLETADO").build();
        orden.setId(1L);

        when(ordenPickingRepository.findByIdForUpdate(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.eq(1L))).thenReturn(Optional.of(orden));

        assertThrows(OperacionInvalidaException.class,
                () -> pickingService.cancelar(1L, 1L));
    }

    @Test
    void deberiaFallarAlEjecutarOrdenNoEnPendiente() {
        OrdenPicking orden = OrdenPicking.builder()
                .empresa(empresa).bodega(bodega).estado("COMPLETADO").build();
        orden.setId(1L);

        when(ordenPickingRepository.findByIdForUpdate(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.eq(1L))).thenReturn(Optional.of(orden));

        assertThrows(OperacionInvalidaException.class,
                () -> pickingService.ejecutar(1L, 1L));
    }

    @Test
    void deberiaFallarSiEmpresaNoExiste() {
        when(empresaRepository.findById(999L)).thenReturn(Optional.empty());

        CrearOrdenPickingRequest request = new CrearOrdenPickingRequest(
                1L, com.exodia.inventario.domain.enums.TipoPicking.GENERAL,
                null, null, null, List.of());

        assertThrows(EntidadNoEncontradaException.class,
                () -> pickingService.crear(999L, request));
    }

    // ── Tests de guards nuevos (politica MANUAL, empresa, bodega, producto) ──

    @Test
    void deberiaEjecutarPickingManual() {
        Unidad unidad = Unidad.builder().empresa(empresa).nombre("UND").abreviatura("UND").build();
        unidad.setId(1L);

        EstadoContenedor estadoDisponible = EstadoContenedor.builder()
                .codigo("DISPONIBLE").nombre("Disponible").build();
        estadoDisponible.setId(1L);

        Contenedor contenedor = Contenedor.builder()
                .empresa(empresa).bodega(bodega).productoId(100L).unidad(unidad)
                .estado(estadoDisponible).codigoBarras("INV001").build();
        contenedor.setId(10L);

        PickingLinea linea = PickingLinea.builder()
                .productoId(100L).unidad(unidad)
                .cantidadSolicitada(new BigDecimal("5")).contenedorId(10L).build();
        linea.setId(1L);

        OrdenPicking orden = OrdenPicking.builder()
                .empresa(empresa).bodega(bodega).estado("PENDIENTE").numeroOrden("PKG001").build();
        orden.setId(1L);
        orden.getLineas().add(linea);
        linea.setOrdenPicking(orden);

        ConfiguracionEmpresa config = ConfiguracionEmpresa.builder().politicaSalida("MANUAL").build();

        when(ordenPickingRepository.findByIdForUpdate(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.eq(1L))).thenReturn(Optional.of(orden));
        when(configuracionEmpresaService.obtenerEntidadOCrear(1L)).thenReturn(config);
        when(contenedorRepository.findByIdForUpdate(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.eq(10L))).thenReturn(Optional.of(contenedor));
        when(stockQueryService.obtenerStockDisponible(10L)).thenReturn(new BigDecimal("20"));
        when(politicaDeduccionStock.evaluar(any(), any(), any()))
                .thenReturn(new com.exodia.inventario.domain.politica.PoliticaDeduccionStock
                        .ResultadoValidacion(true, "OK"));
        when(operacionService.crearOperacion(any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(com.exodia.inventario.domain.modelo.contenedor.Operacion.builder().build());
        when(ordenPickingRepository.save(any(OrdenPicking.class))).thenAnswer(inv -> inv.getArgument(0));
        when(pickingMapper.toResponse(any(OrdenPicking.class)))
                .thenReturn(new OrdenPickingResponse(1L, "PKG001", 1L, "GENERAL",
                        null, null, "COMPLETADO", null, null, List.of(), null, null));

        OrdenPickingResponse response = pickingService.ejecutar(1L, 1L);

        assertNotNull(response);
        assertEquals("COMPLETADO", response.estado());
    }

    @Test
    void deberiaFallarPickingManualSinContenedorId() {
        Unidad unidad = Unidad.builder().empresa(empresa).nombre("UND").abreviatura("UND").build();
        unidad.setId(1L);

        PickingLinea linea = PickingLinea.builder()
                .productoId(100L).unidad(unidad)
                .cantidadSolicitada(new BigDecimal("5")).contenedorId(null).build();
        linea.setId(1L);

        OrdenPicking orden = OrdenPicking.builder()
                .empresa(empresa).bodega(bodega).estado("PENDIENTE").numeroOrden("PKG001").build();
        orden.setId(1L);
        orden.getLineas().add(linea);
        linea.setOrdenPicking(orden);

        ConfiguracionEmpresa config = ConfiguracionEmpresa.builder().politicaSalida("MANUAL").build();

        when(ordenPickingRepository.findByIdForUpdate(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.eq(1L))).thenReturn(Optional.of(orden));
        when(configuracionEmpresaService.obtenerEntidadOCrear(1L)).thenReturn(config);

        assertThrows(OperacionInvalidaException.class,
                () -> pickingService.ejecutar(1L, 1L));
    }

    @Test
    void deberiaFallarSiContenedorNoPertenecaAEmpresa() {
        Empresa otraEmpresa = Empresa.builder().codigo("EMP2").nombre("Otra").build();
        otraEmpresa.setId(2L);

        Unidad unidad = Unidad.builder().empresa(empresa).nombre("UND").abreviatura("UND").build();
        unidad.setId(1L);

        EstadoContenedor estadoDisponible = EstadoContenedor.builder()
                .codigo("DISPONIBLE").nombre("Disponible").build();

        Contenedor contenedor = Contenedor.builder()
                .empresa(otraEmpresa).bodega(bodega).productoId(100L).unidad(unidad)
                .estado(estadoDisponible).codigoBarras("INV001").build();
        contenedor.setId(10L);

        PickingLinea linea = PickingLinea.builder()
                .productoId(100L).unidad(unidad)
                .cantidadSolicitada(new BigDecimal("5")).contenedorId(10L).build();
        linea.setId(1L);

        OrdenPicking orden = OrdenPicking.builder()
                .empresa(empresa).bodega(bodega).estado("PENDIENTE").numeroOrden("PKG001").build();
        orden.setId(1L);
        orden.getLineas().add(linea);
        linea.setOrdenPicking(orden);

        ConfiguracionEmpresa config = ConfiguracionEmpresa.builder().politicaSalida("MANUAL").build();

        when(ordenPickingRepository.findByIdForUpdate(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.eq(1L))).thenReturn(Optional.of(orden));
        when(configuracionEmpresaService.obtenerEntidadOCrear(1L)).thenReturn(config);
        when(contenedorRepository.findByIdForUpdate(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.eq(10L))).thenReturn(Optional.of(contenedor));

        assertThrows(OperacionInvalidaException.class,
                () -> pickingService.ejecutar(1L, 1L));
    }

    @Test
    void deberiaFallarSiContenedorEnOtraBodega() {
        Bodega otraBodega = Bodega.builder().empresa(empresa).codigo("BOD2").nombre("Otra").build();
        otraBodega.setId(2L);

        Unidad unidad = Unidad.builder().empresa(empresa).nombre("UND").abreviatura("UND").build();
        unidad.setId(1L);

        EstadoContenedor estadoDisponible = EstadoContenedor.builder()
                .codigo("DISPONIBLE").nombre("Disponible").build();

        Contenedor contenedor = Contenedor.builder()
                .empresa(empresa).bodega(otraBodega).productoId(100L).unidad(unidad)
                .estado(estadoDisponible).codigoBarras("INV001").build();
        contenedor.setId(10L);

        PickingLinea linea = PickingLinea.builder()
                .productoId(100L).unidad(unidad)
                .cantidadSolicitada(new BigDecimal("5")).contenedorId(10L).build();
        linea.setId(1L);

        OrdenPicking orden = OrdenPicking.builder()
                .empresa(empresa).bodega(bodega).estado("PENDIENTE").numeroOrden("PKG001").build();
        orden.setId(1L);
        orden.getLineas().add(linea);
        linea.setOrdenPicking(orden);

        ConfiguracionEmpresa config = ConfiguracionEmpresa.builder().politicaSalida("MANUAL").build();

        when(ordenPickingRepository.findByIdForUpdate(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.eq(1L))).thenReturn(Optional.of(orden));
        when(configuracionEmpresaService.obtenerEntidadOCrear(1L)).thenReturn(config);
        when(contenedorRepository.findByIdForUpdate(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.eq(10L))).thenReturn(Optional.of(contenedor));

        assertThrows(OperacionInvalidaException.class,
                () -> pickingService.ejecutar(1L, 1L));
    }

    @Test
    void deberiaFallarSiContenedorProductoNoCoincide() {
        Unidad unidad = Unidad.builder().empresa(empresa).nombre("UND").abreviatura("UND").build();
        unidad.setId(1L);

        EstadoContenedor estadoDisponible = EstadoContenedor.builder()
                .codigo("DISPONIBLE").nombre("Disponible").build();

        Contenedor contenedor = Contenedor.builder()
                .empresa(empresa).bodega(bodega).productoId(999L).unidad(unidad)
                .estado(estadoDisponible).codigoBarras("INV001").build();
        contenedor.setId(10L);

        PickingLinea linea = PickingLinea.builder()
                .productoId(100L).unidad(unidad)
                .cantidadSolicitada(new BigDecimal("5")).contenedorId(10L).build();
        linea.setId(1L);

        OrdenPicking orden = OrdenPicking.builder()
                .empresa(empresa).bodega(bodega).estado("PENDIENTE").numeroOrden("PKG001").build();
        orden.setId(1L);
        orden.getLineas().add(linea);
        linea.setOrdenPicking(orden);

        ConfiguracionEmpresa config = ConfiguracionEmpresa.builder().politicaSalida("MANUAL").build();

        when(ordenPickingRepository.findByIdForUpdate(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.eq(1L))).thenReturn(Optional.of(orden));
        when(configuracionEmpresaService.obtenerEntidadOCrear(1L)).thenReturn(config);
        when(contenedorRepository.findByIdForUpdate(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.eq(10L))).thenReturn(Optional.of(contenedor));

        assertThrows(OperacionInvalidaException.class,
                () -> pickingService.ejecutar(1L, 1L));
    }
}
