package com.exodia.inventario.unit.aplicacion.consulta;

import com.exodia.inventario.aplicacion.consulta.StockQueryService;
import com.exodia.inventario.aplicacion.consulta.impl.EtiquetaInventarioServiceImpl;
import com.exodia.inventario.domain.enums.TipoUbicacion;
import com.exodia.inventario.domain.modelo.catalogo.Bodega;
import com.exodia.inventario.domain.modelo.catalogo.Empresa;
import com.exodia.inventario.domain.modelo.catalogo.EstadoContenedor;
import com.exodia.inventario.domain.modelo.catalogo.Ubicacion;
import com.exodia.inventario.domain.modelo.catalogo.Unidad;
import com.exodia.inventario.domain.modelo.contenedor.Contenedor;
import com.exodia.inventario.infraestructura.integracion.ProductoAdapter;
import com.exodia.inventario.interfaz.dto.response.EtiquetaResponse;
import com.exodia.inventario.repository.catalogo.UbicacionRepository;
import com.exodia.inventario.repository.contenedor.ContenedorRepository;
import com.exodia.codigos.FormatoImagen;
import com.exodia.codigos.estandar.Codigos;
import com.exodia.inventario.aplicacion.consulta.etiqueta.CompositorEtiquetas;
import com.exodia.inventario.aplicacion.consulta.etiqueta.EnlaceQr;
import com.exodia.inventario.infraestructura.etiqueta.ImpresorEtiquetas;
import com.exodia.inventario.repository.catalogo.EmpresaRepository;
import com.exodia.inventario.repository.extension.ConfiguracionEmpresaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@Tag("unit")
@ExtendWith(MockitoExtension.class)
class EtiquetaInventarioServiceTest {

    @Mock private ContenedorRepository contenedorRepository;
    @Mock private com.exodia.inventario.repository.recepcion.RecepcionRepository recepcionRepository;
    @Mock private UbicacionRepository ubicacionRepository;
    @Mock private StockQueryService stockQueryService;
    @Mock private com.exodia.inventario.repository.estructura.NodoEstructuraRepository nodoRepository;
    @Mock private ProductoAdapter productos;
    @Mock private EmpresaRepository empresas;
    @Mock private ConfiguracionEmpresaRepository configuraciones;

    private EtiquetaInventarioServiceImpl etiquetaInventarioService;

    @BeforeEach
    void preparar() {
        var compositor = new CompositorEtiquetas(productos, new EnlaceQr("", empresas, configuraciones));
        etiquetaInventarioService = new EtiquetaInventarioServiceImpl(org.mockito.Mockito.mock(com.exodia.inventario.aplicacion.acceso.AlcanceBodegas.class), contenedorRepository, recepcionRepository,
                ubicacionRepository, stockQueryService, nodoRepository, compositor,
                new ImpresorEtiquetas(Codigos.componedorEtiquetas()), List.of(), productos,
                org.mockito.Mockito.mock(com.exodia.inventario.repository.catalogo.BodegaRepository.class));
    }

    @Test
    void deberiaGenerarEtiquetaDeContenedorConZplYSvg() {
        Empresa empresa = Empresa.builder().codigo("EMP").nombre("Empresa").build();
        empresa.setId(1L);

        Bodega bodega = Bodega.builder().empresa(empresa).codigo("BOD1").nombre("Principal").build();
        bodega.setId(10L);

        Unidad unidad = Unidad.builder().empresa(empresa).nombre("Unidad").abreviatura("UND").build();
        unidad.setId(2L);

        Ubicacion ubicacion = Ubicacion.builder()
                .bodega(bodega)
                .codigo("A-01")
                .nombre("Rack A-01")
                .tipoUbicacion(TipoUbicacion.GENERAL)
                .build();
        ubicacion.setId(5L);

        EstadoContenedor estado = EstadoContenedor.builder().codigo("DISPONIBLE").nombre("Disponible").build();
        estado.setId(1L);

        Contenedor contenedor = Contenedor.builder()
                .empresa(empresa)
                .codigoBarras("INV000123")
                .productoId(100L)
                .unidad(unidad)
                .bodega(bodega)
                .ubicacion(ubicacion)
                .numeroLote("L001")
                .fechaVencimiento(LocalDate.parse("2026-05-01"))
                .estado(estado)
                .build();
        contenedor.setId(99L);
        contenedor.setActivo(true);

        when(contenedorRepository.findById(99L)).thenReturn(Optional.of(contenedor));
        when(stockQueryService.obtenerStockContenedorPorEmpresa(1L, 99L))
                .thenReturn(new BigDecimal("12.500"));

        when(productos.describir(1L, Set.of(100L)))
                .thenReturn(Map.of(100L, new ProductoAdapter.Ficha("CLV-1", "Clavos de acero")));

        EtiquetaResponse response = etiquetaInventarioService.generarEtiquetaContenedor(1L, 99L);

        assertEquals("CONTENEDOR", response.tipoEtiqueta());
        assertEquals("INV000123", response.codigoBarras());
        assertTrue(response.zpl().contains("^FDINV000123^FS"));
        assertTrue(response.svgVistaPrevia().contains(">INV000123</text>"));
        assertTrue(response.svgVistaPrevia().split("<rect").length > 20);
        assertTrue(response.detalles().contains("Stock: 12.5"));
        assertEquals("CLV-1 - Clavos de acero", response.subtitulo());
        assertTrue(response.detalles().contains("Producto: CLV-1 - Clavos de acero"));
        assertTrue(response.detalles().contains("Unidad: Unidad"));
        assertTrue(response.zpl().contains("^FDCLV-1 - Clavos de acero^FS"));
        sinIds(response, "100");

        when(productos.describir(1L, Set.of(100L))).thenReturn(Map.of());
        EtiquetaResponse sinCatalogo = etiquetaInventarioService.generarEtiquetaContenedor(1L, 99L);
        assertEquals("", sinCatalogo.subtitulo());
        assertEquals("INV000123", sinCatalogo.codigoBarras());
        assertFalse(sinCatalogo.detalles().stream().anyMatch(d -> d.startsWith("Producto")));
        sinIds(sinCatalogo, "100");
    }

    private static void sinIds(EtiquetaResponse etiqueta, String productoId) {
        String textos = etiqueta.titulo() + "|" + etiqueta.subtitulo() + "|" + String.join("|", etiqueta.detalles());
        assertFalse(textos.matches("(?s).*(?<![\\d.-])" + productoId + "(?![\\d.]).*"), textos);
        assertFalse(textos.contains("Prod "), textos);
    }

    @Test
    void deberiaUsarCodigoDeUbicacionComoBarcodeSiNoTieneUnoPropio() {
        Empresa empresa = Empresa.builder().codigo("EMP").nombre("Empresa").build();
        empresa.setId(1L);

        Bodega bodega = Bodega.builder().empresa(empresa).codigo("BOD1").nombre("Principal").build();
        bodega.setId(10L);

        Ubicacion ubicacion = Ubicacion.builder()
                .bodega(bodega)
                .codigo("UBI-001")
                .nombre("Archivo 1")
                .tipoUbicacion(TipoUbicacion.RECEPCION)
                .build();
        ubicacion.setId(7L);
        ubicacion.setActivo(true);

        when(ubicacionRepository.findById(7L)).thenReturn(Optional.of(ubicacion));

        EtiquetaResponse response = etiquetaInventarioService.generarEtiquetaUbicacion(1L, 7L);

        assertEquals("UBI-001", response.codigoBarras());
        assertTrue(response.zpl().contains("^FDUBI-001^FS"));
    }

    @Test
    void elPngDeLaEtiquetaSeDecodificaComoCode128ConElValorDelContenedor() throws Exception {
        Empresa empresa = Empresa.builder().codigo("EMP").nombre("Empresa").build();
        empresa.setId(1L);
        Bodega bodega = Bodega.builder().empresa(empresa).codigo("BOD1").nombre("Principal").build();
        bodega.setId(10L);
        Unidad unidad = Unidad.builder().empresa(empresa).nombre("Unidad").abreviatura("UND").build();
        Contenedor contenedor = Contenedor.builder().empresa(empresa).codigoBarras("INV000123").productoId(100L)
                .unidad(unidad).bodega(bodega).build();
        contenedor.setId(99L);
        contenedor.setActivo(true);
        when(contenedorRepository.findById(99L)).thenReturn(Optional.of(contenedor));
        when(stockQueryService.obtenerStockContenedorPorEmpresa(1L, 99L)).thenReturn(BigDecimal.TEN);

        byte[] png = etiquetaInventarioService.generarImagenContenedor(1L, 99L, FormatoImagen.PNG).contenido();

        java.awt.image.BufferedImage imagen = javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(png));
        int[] pixeles = imagen.getRGB(0, 0, imagen.getWidth(), imagen.getHeight(), null, 0, imagen.getWidth());
        var mapa = new java.util.EnumMap<com.google.zxing.DecodeHintType, Object>(com.google.zxing.DecodeHintType.class);
        mapa.put(com.google.zxing.DecodeHintType.TRY_HARDER, Boolean.TRUE);
        mapa.put(com.google.zxing.DecodeHintType.POSSIBLE_FORMATS, List.of(com.google.zxing.BarcodeFormat.CODE_128));
        var resultado = new com.google.zxing.MultiFormatReader().decode(new com.google.zxing.BinaryBitmap(
                new com.google.zxing.common.HybridBinarizer(new com.google.zxing.RGBLuminanceSource(
                        imagen.getWidth(), imagen.getHeight(), pixeles))), mapa);
        assertEquals("INV000123", resultado.getText());
    }
}
