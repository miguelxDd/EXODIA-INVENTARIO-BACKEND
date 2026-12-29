package com.exodia.inventario.unit.aplicacion.comando;

import com.exodia.inventario.aplicacion.comando.BarcodeService;
import com.exodia.inventario.aplicacion.comando.LoteService;
import com.exodia.inventario.aplicacion.comando.MermaService;
import com.exodia.inventario.aplicacion.comando.OperacionService;
import com.exodia.inventario.aplicacion.comando.impl.RecepcionServiceImpl;
import com.exodia.inventario.domain.enums.TipoOperacionCodigo;
import com.exodia.inventario.domain.enums.TipoReferencia;
import com.exodia.inventario.domain.modelo.catalogo.*;
import com.exodia.inventario.domain.modelo.contenedor.Contenedor;
import com.exodia.inventario.domain.modelo.contenedor.Operacion;
import com.exodia.inventario.domain.modelo.recepcion.Recepcion;
import com.exodia.inventario.exception.EntidadNoEncontradaException;
import com.exodia.inventario.interfaz.dto.request.CrearRecepcionRequest;
import com.exodia.inventario.interfaz.dto.request.RecepcionLineaRequest;
import com.exodia.inventario.interfaz.dto.response.RecepcionResponse;
import com.exodia.inventario.interfaz.mapper.RecepcionMapper;
import com.exodia.inventario.domain.enums.EstadoContenedorCodigo;
import com.exodia.inventario.repository.catalogo.BodegaRepository;
import com.exodia.inventario.repository.catalogo.EmpresaRepository;
import com.exodia.inventario.repository.catalogo.EstadoContenedorRepository;
import com.exodia.inventario.repository.catalogo.UnidadRepository;
import com.exodia.inventario.repository.catalogo.UbicacionRepository;
import com.exodia.inventario.repository.contenedor.ContenedorRepository;
import com.exodia.inventario.aplicacion.comando.origen.OrigenRecepcion;
import com.exodia.inventario.infraestructura.integracion.ProductoAdapter;
import com.exodia.inventario.repository.recepcion.RecepcionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@Tag("unit")
@ExtendWith(MockitoExtension.class)
class RecepcionServiceTest {

    @Mock private RecepcionRepository recepcionRepository;
    @Mock private EmpresaRepository empresaRepository;
    @Mock private BodegaRepository bodegaRepository;
    @Mock private UnidadRepository unidadRepository;
    @Mock private UbicacionRepository ubicacionRepository;
    @Mock private ContenedorRepository contenedorRepository;
    @Mock private EstadoContenedorRepository estadoContenedorRepository;
    @Mock private OperacionService operacionService;
    @Mock private BarcodeService barcodeService;
    @Mock private com.exodia.inventario.aplicacion.comando.AsignadorSscc asignadorSscc;
    @Mock private LoteService loteService;
    @Mock private MermaService mermaService;
    @Mock private com.exodia.inventario.aplicacion.comando.CodigosReservados codigosReservados;
    @Mock private ProductoAdapter productoAdapter;
    @Spy private List<OrigenRecepcion> origenes = new ArrayList<>();
    @Mock private RecepcionMapper recepcionMapper;
    @Mock private ApplicationEventPublisher eventPublisher;

    @Mock private com.exodia.inventario.aplicacion.comando.costeo.CosteoService costeo;
    @Mock private com.exodia.inventario.aplicacion.comando.RespaldoService respaldos;
    @Mock private com.exodia.inventario.infraestructura.integracion.TerceroAdapter terceros;
    @org.mockito.Spy private com.exodia.inventario.aplicacion.comando.costeo.ClasificadorOrigenCosto clasificador = new com.exodia.inventario.aplicacion.comando.costeo.ClasificadorOrigenCosto();
    @Mock private com.exodia.inventario.aplicacion.comando.VerificadorCodigoLibre codigos;
    @Mock private com.exodia.inventario.aplicacion.comando.ConfiguracionEmpresaService configuracionEmpresa;

        @Mock private com.exodia.inventario.aplicacion.comando.unidad.LocalizadorUnidad unidades;
    @Mock private com.exodia.inventario.aplicacion.comando.unidad.BloqueoProducto bloqueoProducto;
    @Mock private com.exodia.inventario.aplicacion.comando.ingreso.GuardiaIngreso guardia;
    @Mock private com.exodia.inventario.aplicacion.comando.almacen.UbicacionesDeBodega ubicacionesDeBodega;
    @Mock private com.exodia.inventario.aplicacion.acceso.AlcanceBodegas alcanceBodegas;
    @InjectMocks
    private RecepcionServiceImpl recepcionService;

    private Empresa empresa;
    private Bodega bodega;
    private Unidad unidad;
    private Ubicacion ubicacion;

    @BeforeEach
    void setUp() {
        org.mockito.Mockito.lenient().when(unidades.buscar(org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any())).thenAnswer(i -> unidadRepository.findById(i.getArgument(1)));
        empresa = Empresa.builder().codigo("EMP1").nombre("Test").build();
        empresa.setId(1L);

        bodega = Bodega.builder().empresa(empresa).codigo("BOD1").nombre("Bodega").build();
        bodega.setId(1L);

        unidad = Unidad.builder().empresa(empresa).nombre("Unidad").abreviatura("UND").build();
        unidad.setId(1L);
        unidad.setActivo(true);

        ubicacion = Ubicacion.builder().bodega(bodega).nombre("Ubicacion").build();
        ubicacion.setId(1L);
        ubicacion.setActivo(true);
    }

    @Test
    void deberiaCrearRecepcionExitosamente() {
        RecepcionLineaRequest lineaReq = new RecepcionLineaRequest(
                100L, 1L, 1L, new BigDecimal("10"), null,
                new BigDecimal("50.00"), null, null, null, null);

        CrearRecepcionRequest request = new CrearRecepcionRequest(
                1L, "MANUAL", null, null, null, List.of(lineaReq));

        EstadoContenedor estadoDisponible = EstadoContenedor.builder()
                .codigo(EstadoContenedorCodigo.DISPONIBLE.getCodigo())
                .nombre("Disponible").build();
        estadoDisponible.setId(1L);

        when(empresaRepository.findById(1L)).thenReturn(Optional.of(empresa));
        when(bodegaRepository.findById(1L)).thenReturn(Optional.of(bodega));
        when(estadoContenedorRepository.findByCodigo(EstadoContenedorCodigo.DISPONIBLE.getCodigo()))
                .thenReturn(Optional.of(estadoDisponible));
        when(unidadRepository.findById(1L)).thenReturn(Optional.of(unidad));
        when(ubicacionRepository.findById(1L)).thenReturn(Optional.of(ubicacion));
        when(barcodeService.generarBarcode(eq(1L), eq("REC"))).thenReturn("REC00000001");
        when(barcodeService.generarBarcode(eq(1L))).thenReturn("INV00000001");
        when(contenedorRepository.save(any(Contenedor.class))).thenAnswer(inv -> {
            Contenedor c = inv.getArgument(0);
            c.setId(1L);
            return c;
        });
        when(operacionService.crearSinValorizar(any(), eq(TipoOperacionCodigo.RECEPCION),
                any(), any(), eq(TipoReferencia.RECEPCION), any()))
                .thenReturn(operacionSinValorizar());
        when(recepcionRepository.save(any(Recepcion.class))).thenAnswer(inv -> {
            Recepcion r = inv.getArgument(0);
            r.setId(1L);
            return r;
        });
        when(recepcionMapper.toResponse(any(Recepcion.class)))
                .thenReturn(new RecepcionResponse(1L, "REC00000001", 1L, "MANUAL",
                        null, null, "CONFIRMADO", null, List.of(), null, null));

        RecepcionResponse response = recepcionService.crear(1L, "clave-0001", request);

        assertNotNull(response);
        assertEquals("REC00000001", response.numeroRecepcion());
        verify(operacionService).crearSinValorizar(any(), eq(TipoOperacionCodigo.RECEPCION),
                any(), any(), eq(TipoReferencia.RECEPCION), any());
        verify(costeo).valorizar(any(), eq(TipoOperacionCodigo.RECEPCION), eq(new BigDecimal("10")), any(), any());
        verifyNoInteractions(mermaService);
        verify(eventPublisher).publishEvent(any(Object.class));
    }

    @Test
    void deberiaRegistrarMermaAutomaticaSiLaLineaLaIncluye() {
        RecepcionLineaRequest lineaReq = new RecepcionLineaRequest(
                100L, 1L, 1L, new BigDecimal("10"), new BigDecimal("2"),
                new BigDecimal("50.00"), null, null, null, null);

        CrearRecepcionRequest request = new CrearRecepcionRequest(
                1L, "MANUAL", null, null, null, List.of(lineaReq));

        EstadoContenedor estadoDisponible = EstadoContenedor.builder()
                .codigo(EstadoContenedorCodigo.DISPONIBLE.getCodigo())
                .nombre("Disponible").build();
        estadoDisponible.setId(1L);

        when(empresaRepository.findById(1L)).thenReturn(Optional.of(empresa));
        when(bodegaRepository.findById(1L)).thenReturn(Optional.of(bodega));
        when(estadoContenedorRepository.findByCodigo(EstadoContenedorCodigo.DISPONIBLE.getCodigo()))
                .thenReturn(Optional.of(estadoDisponible));
        when(unidadRepository.findById(1L)).thenReturn(Optional.of(unidad));
        when(ubicacionRepository.findById(1L)).thenReturn(Optional.of(ubicacion));
        when(barcodeService.generarBarcode(eq(1L), eq("REC"))).thenReturn("REC00000001");
        when(barcodeService.generarBarcode(eq(1L))).thenReturn("INV00000001");
        when(contenedorRepository.save(any(Contenedor.class))).thenAnswer(inv -> {
            Contenedor c = inv.getArgument(0);
            c.setId(1L);
            return c;
        });
        when(operacionService.crearSinValorizar(any(), eq(TipoOperacionCodigo.RECEPCION),
                any(), any(), eq(TipoReferencia.RECEPCION), any()))
                .thenReturn(operacionSinValorizar());
        when(recepcionRepository.save(any(Recepcion.class))).thenAnswer(inv -> {
            Recepcion r = inv.getArgument(0);
            r.setId(1L);
            return r;
        });
        when(recepcionMapper.toResponse(any(Recepcion.class)))
                .thenReturn(new RecepcionResponse(1L, "REC00000001", 1L, "MANUAL",
                        null, null, "CONFIRMADO", null, List.of(), null, null));

        RecepcionResponse response = recepcionService.crear(1L, "clave-0001", request);

        assertNotNull(response);
        verify(mermaService).registrarAutomaticaEnRecepcion(
                eq(1L), eq(1L), eq(new BigDecimal("2")), contains("Recepción REC00000001"));
    }

    private Operacion operacionSinValorizar() {
        return Operacion.builder().empresa(empresa).fechaOperacion(java.time.OffsetDateTime.now()).build();
    }

    @Test
    void deberiaFallarSiEmpresaNoExiste() {
        when(empresaRepository.findById(999L)).thenReturn(Optional.empty());

        CrearRecepcionRequest request = new CrearRecepcionRequest(1L, "MANUAL", null, null, null, List.of());

        assertThrows(EntidadNoEncontradaException.class,
                () -> recepcionService.crear(999L, "clave-0001", request));
    }

    @Test
    void deberiaFallarSiBodegaNoExisteONoEsDeLaEmpresa() {
        when(empresaRepository.findById(1L)).thenReturn(Optional.of(empresa));
        when(bodegaRepository.findById(999L)).thenReturn(Optional.empty());

        CrearRecepcionRequest request = new CrearRecepcionRequest(999L, "MANUAL", null, null, null, List.of());

        assertThrows(EntidadNoEncontradaException.class,
                () -> recepcionService.crear(1L, "clave-0001", request));
    }

    @Test
    void deberiaPrepararElOrigenAntesDeCrearStockYConfirmarloAlFinalConElProveedorResuelto() {
        OrigenRecepcion origen = mock(OrigenRecepcion.class);
        when(origen.tipo()).thenReturn(com.exodia.inventario.domain.enums.TipoRecepcion.ORDEN_COMPRA);
        when(origen.tipoOperacion()).thenReturn(com.exodia.inventario.domain.enums.TipoOperacionCodigo.RECEPCION);
        when(origen.preparar(eq(1L), any())).thenReturn(OrigenRecepcion.Preparacion.de(9L));
        origenes.add(origen);

        RecepcionLineaRequest lineaReq = new RecepcionLineaRequest(
                100L, 1L, 1L, new BigDecimal("10"), null, new BigDecimal("50.00"), null, null, null, null);
        CrearRecepcionRequest request = new CrearRecepcionRequest(
                1L, "ORDEN_COMPRA", 55L, null, null, List.of(lineaReq));

        EstadoContenedor estadoDisponible = EstadoContenedor.builder()
                .codigo(EstadoContenedorCodigo.DISPONIBLE.getCodigo()).nombre("Disponible").build();
        estadoDisponible.setId(1L);
        when(empresaRepository.findById(1L)).thenReturn(Optional.of(empresa));
        when(bodegaRepository.findById(1L)).thenReturn(Optional.of(bodega));
        when(estadoContenedorRepository.findByCodigo(EstadoContenedorCodigo.DISPONIBLE.getCodigo()))
                .thenReturn(Optional.of(estadoDisponible));
        when(unidadRepository.findById(1L)).thenReturn(Optional.of(unidad));
        when(ubicacionRepository.findById(1L)).thenReturn(Optional.of(ubicacion));
        when(barcodeService.generarBarcode(eq(1L), eq("REC"))).thenReturn("REC00000001");
        when(barcodeService.generarBarcode(eq(1L))).thenReturn("INV00000001");
        when(contenedorRepository.save(any(Contenedor.class))).thenAnswer(inv -> {
            Contenedor c = inv.getArgument(0);
            c.setId(1L);
            return c;
        });
        when(operacionService.crearSinValorizar(any(), eq(TipoOperacionCodigo.RECEPCION),
                any(), any(), eq(TipoReferencia.RECEPCION), any()))
                .thenReturn(operacionSinValorizar());
        when(recepcionRepository.save(any(Recepcion.class))).thenAnswer(inv -> {
            Recepcion r = inv.getArgument(0);
            r.setId(1L);
            return r;
        });
        when(recepcionMapper.toResponse(any(Recepcion.class)))
                .thenReturn(new RecepcionResponse(1L, "REC00000001", 1L, "ORDEN_COMPRA",
                        null, null, "CONFIRMADO", null, List.of(), null, null));

        when(origen.normalizar(1L, request)).thenReturn(request);

        recepcionService.crear(1L, "clave-0001", request);

        var orden = inOrder(origen, productoAdapter, operacionService, costeo, eventPublisher);
        orden.verify(origen).preparar(1L, request);
        orden.verify(productoAdapter).verificar(eq(1L), any(), eq(java.util.Set.of(9L)));
        orden.verify(operacionService).crearSinValorizar(any(), any(), any(), any(), any(), any());
        orden.verify(origen).confirmar(1L, "clave-0001", request, 9L);
        orden.verify(costeo).valorizar(any(), any(), any(), any(), any());
        orden.verify(eventPublisher).publishEvent(any(Object.class));
    }

    @Test
    void noCreaStockSiElOrigenRechazaLaRecepcion() {
        OrigenRecepcion origen = mock(OrigenRecepcion.class);
        when(origen.tipo()).thenReturn(com.exodia.inventario.domain.enums.TipoRecepcion.ORDEN_COMPRA);
        when(origen.preparar(eq(1L), any())).thenThrow(new com.exodia.inventario.exception.OperacionInvalidaException("no"));
        origenes.add(origen);
        when(empresaRepository.findById(1L)).thenReturn(Optional.of(empresa));
        when(bodegaRepository.findById(1L)).thenReturn(Optional.of(bodega));

        CrearRecepcionRequest request = new CrearRecepcionRequest(1L, "ORDEN_COMPRA", 55L, null, null, List.of());

        assertThrows(com.exodia.inventario.exception.OperacionInvalidaException.class,
                () -> recepcionService.crear(1L, "clave-0001", request));
        verifyNoInteractions(operacionService, contenedorRepository);
        verify(origen, never()).confirmar(any(), any(), any(), any());
    }
}
