package com.exodia.inventario.unit.aplicacion.comando;

import com.exodia.inventario.aplicacion.comando.OperacionService;
import com.exodia.inventario.aplicacion.comando.impl.MermaServiceImpl;
import com.exodia.inventario.aplicacion.consulta.StockQueryService;
import com.exodia.inventario.domain.enums.MotivoMermaCodigo;
import com.exodia.inventario.domain.enums.TipoOperacionCodigo;
import com.exodia.inventario.domain.modelo.catalogo.Bodega;
import com.exodia.inventario.domain.modelo.catalogo.Empresa;
import com.exodia.inventario.domain.modelo.catalogo.EstadoContenedor;
import com.exodia.inventario.domain.modelo.contenedor.Contenedor;
import com.exodia.inventario.domain.modelo.contenedor.Operacion;
import com.exodia.inventario.domain.modelo.extension.RegistroMerma;
import com.exodia.inventario.domain.politica.PoliticaDeduccionStock;
import com.exodia.inventario.exception.StockInsuficienteException;
import com.exodia.inventario.interfaz.dto.request.CrearMermaRequest;
import com.exodia.inventario.interfaz.dto.response.MermaResponse;
import com.exodia.inventario.interfaz.mapper.MermaMapper;
import com.exodia.inventario.repository.contenedor.ContenedorRepository;
import com.exodia.inventario.repository.extension.ConfigMermaRepository;
import com.exodia.inventario.repository.extension.ConfiguracionProductoRepository;
import com.exodia.inventario.repository.extension.RegistroMermaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@Tag("unit")
@ExtendWith(MockitoExtension.class)
class MermaServiceTest {

    @Mock private RegistroMermaRepository registroMermaRepository;
    @Mock private ConfigMermaRepository configMermaRepository;
    @Mock private ConfiguracionProductoRepository configuracionProductoRepository;
    @Mock private ContenedorRepository contenedorRepository;
    @Mock private OperacionService operacionService;
    @Mock private StockQueryService stockQueryService;
    @Mock private PoliticaDeduccionStock politicaDeduccionStock;
    @Mock private MermaMapper mermaMapper;
    @Mock private ApplicationEventPublisher eventPublisher;

    @Mock private com.exodia.inventario.aplicacion.comando.RespaldoService respaldos;
    @Mock private com.exodia.inventario.domain.politica.EstrategiaMermaSugerida mermaSugerida;

    @Mock private com.exodia.inventario.aplicacion.comando.merma.ApartadosPendientes apartados;
    @Mock private com.exodia.inventario.aplicacion.comando.almacen.CatalogoTiposAlmacen catalogo;
    @Mock private com.exodia.inventario.aplicacion.comando.merma.LocalizadorContenedor localizador;
    @Mock private com.exodia.inventario.aplicacion.acceso.AlcanceBodegas alcanceBodegas;
    @InjectMocks
    private MermaServiceImpl mermaService;

    private Contenedor contenedor;

    @BeforeEach
    void setUp() {
        org.springframework.test.util.ReflectionTestUtils.setField(mermaService, "limites",
                new com.exodia.inventario.aplicacion.comando.merma.LimitesMerma(configMermaRepository,
                        configuracionProductoRepository, registroMermaRepository));
        org.mockito.Mockito.lenient().when(apartados.de(org.mockito.ArgumentMatchers.any()))
                .thenReturn(java.math.BigDecimal.ZERO);
        org.mockito.Mockito.lenient().when(apartados.motivo(org.mockito.ArgumentMatchers.any()))
                .thenReturn(java.util.Optional.empty());
        org.mockito.Mockito.lenient().when(localizador.id(org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any()))
                .thenAnswer(i -> i.getArgument(1));
        Empresa empresa = Empresa.builder().codigo("EMP1").nombre("Test").build();
        empresa.setId(1L);

        Bodega bodega = Bodega.builder().empresa(empresa).codigo("BOD1").build();
        bodega.setId(1L);

        EstadoContenedor estado = EstadoContenedor.builder().codigo("DISPONIBLE").build();
        estado.setId(1L);

        contenedor = Contenedor.builder()
                .empresa(empresa).codigoBarras("INV001").productoId(100L)
                .bodega(bodega).estado(estado).build();
        contenedor.setId(1L);
    }

    @Test
    void deberiaRegistrarMerma() {
        CrearMermaRequest request = new CrearMermaRequest(
                1L, new BigDecimal("2"), MotivoMermaCodigo.ROTURA, "Merma test");

        when(contenedorRepository.findByIdForUpdate(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.eq(1L))).thenReturn(Optional.of(contenedor));
        when(stockQueryService.obtenerStockDisponible(1L)).thenReturn(new BigDecimal("10"));
        when(politicaDeduccionStock.evaluar(any(), any(), any()))
                .thenReturn(new PoliticaDeduccionStock.ResultadoValidacion(true, null));
        when(operacionService.crearOperacion(any(), eq(TipoOperacionCodigo.MERMA), any(), any()))
                .thenReturn(Operacion.builder().build());
        when(registroMermaRepository.save(any(RegistroMerma.class))).thenAnswer(inv -> {
            RegistroMerma r = inv.getArgument(0);
            r.setId(1L);
            return r;
        });
        when(mermaMapper.toResponse(any(RegistroMerma.class)))
                .thenReturn(new MermaResponse(1L, 1L, new BigDecimal("2"),
                        "MANUAL", "ROTURA", "Merma test", 1L, null, 1L, null, null, null, null, null, null, null, null));

        MermaResponse response = mermaService.registrar(1L, request);

        assertNotNull(response);
        assertEquals("ROTURA", response.motivoCodigo());
        verify(contenedorRepository).findByIdForUpdate(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.eq(1L));
        verify(operacionService).crearOperacion(any(), eq(TipoOperacionCodigo.MERMA), any(), contains("(Rotura)"));
    }

    @Test
    void deberiaFallarSiStockInsuficiente() {
        CrearMermaRequest request = new CrearMermaRequest(
                1L, new BigDecimal("100"), MotivoMermaCodigo.OTRO, "Merma grande");

        when(contenedorRepository.findByIdForUpdate(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.eq(1L))).thenReturn(Optional.of(contenedor));
        when(stockQueryService.obtenerStockDisponible(1L)).thenReturn(new BigDecimal("5"));
        when(politicaDeduccionStock.evaluar(any(), any(), any()))
                .thenReturn(new PoliticaDeduccionStock.ResultadoValidacion(false, "Stock insuficiente"));

        assertThrows(StockInsuficienteException.class,
                () -> mermaService.registrar(1L, request));
    }

    @Test
    void deberiaRegistrarMermaAutomaticaEnRecepcion() {
        when(contenedorRepository.findByIdForUpdate(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.eq(1L))).thenReturn(Optional.of(contenedor));
        when(stockQueryService.obtenerStockDisponible(1L)).thenReturn(new BigDecimal("10"));
        when(politicaDeduccionStock.evaluar(any(), any(), any()))
                .thenReturn(new PoliticaDeduccionStock.ResultadoValidacion(true, null));
        when(operacionService.crearOperacion(any(), eq(TipoOperacionCodigo.MERMA), any(), contains("Merma automática en recepción")))
                .thenReturn(Operacion.builder().build());
        when(registroMermaRepository.save(any(RegistroMerma.class))).thenAnswer(inv -> {
            RegistroMerma r = inv.getArgument(0);
            r.setId(2L);
            return r;
        });
        when(mermaMapper.toResponse(any(RegistroMerma.class)))
                .thenReturn(new MermaResponse(2L, 1L, new BigDecimal("1"),
                        "AUTOMATICA", "RECEPCION", "Recepcion REC0001", 1L, null, 1L, null, null, null, null, null, null, null, null));

        MermaResponse response = mermaService.registrarAutomaticaEnRecepcion(
                1L, 1L, new BigDecimal("1"), "Recepcion REC0001");

        assertNotNull(response);
        assertEquals("AUTOMATICA", response.tipoMerma());
        assertEquals("RECEPCION", response.motivoCodigo());
        verify(operacionService).crearOperacion(
                any(), eq(TipoOperacionCodigo.MERMA), eq(new BigDecimal("1")),
                contains("(Recepción)"));
    }
}
