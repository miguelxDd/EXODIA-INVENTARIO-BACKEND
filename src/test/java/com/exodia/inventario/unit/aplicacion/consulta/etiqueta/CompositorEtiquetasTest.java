package com.exodia.inventario.unit.aplicacion.consulta.etiqueta;

import com.exodia.codigos.FormatoImagen;
import com.exodia.codigos.estandar.Codigos;
import com.exodia.inventario.aplicacion.consulta.etiqueta.CompositorEtiquetas;
import com.exodia.inventario.aplicacion.consulta.etiqueta.ContenidoEtiqueta;
import com.exodia.inventario.aplicacion.consulta.etiqueta.EnlaceQr;
import com.exodia.inventario.domain.enums.PlantillaGs1;
import com.exodia.inventario.domain.enums.SimbologiaEtiqueta;
import com.exodia.inventario.domain.modelo.catalogo.Empresa;
import com.exodia.inventario.domain.modelo.extension.ConfiguracionEmpresa;
import com.exodia.inventario.exception.OperacionInvalidaException;
import com.exodia.inventario.exception.ProductoSinGtinException;
import com.exodia.inventario.exception.SsccNoDisponibleException;
import com.exodia.inventario.infraestructura.etiqueta.ImpresorEtiquetas;
import com.exodia.inventario.infraestructura.integracion.ProductoAdapter;
import com.exodia.inventario.repository.catalogo.EmpresaRepository;
import com.exodia.inventario.repository.extension.ConfiguracionEmpresaRepository;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.DecodeHintType;
import com.google.zxing.MultiFormatReader;
import com.google.zxing.RGBLuminanceSource;
import com.google.zxing.common.HybridBinarizer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@Tag("unit")
class CompositorEtiquetasTest {

    private static final String GTIN = "07501234567893";
    private static final String SSCC = "075012340000000017";

    private final ProductoAdapter productos = mock(ProductoAdapter.class);
    private final EmpresaRepository empresas = mock(EmpresaRepository.class);
    private final ConfiguracionEmpresaRepository configuraciones = mock(ConfiguracionEmpresaRepository.class);
    private final ImpresorEtiquetas impresor = new ImpresorEtiquetas(Codigos.componedorEtiquetas());
    private final CompositorEtiquetas compositor = new CompositorEtiquetas(productos,
            new EnlaceQr("https://erp.ejemplo.test", empresas, configuraciones));

    @BeforeEach
    void preparar() {
        when(productos.gtin(1L, 800L)).thenReturn(Optional.of(GTIN));
        when(empresas.findById(1L)).thenReturn(Optional.of(Empresa.builder().codigo("EMP 1").nombre("Uno").build()));
    }

    private static ContenidoEtiqueta contenedor(String sscc) {
        return new ContenidoEtiqueta("CONTENEDOR", 9L, "INV00000001", "INV00000001", "CLV-1 - Clavos",
                List.of("Bodega: Central · ñ"), true, new ContenidoEtiqueta.Trazable(800L, "CLV-1 - Clavos", "A12",
                LocalDate.of(2027, 12, 31), new ContenidoEtiqueta.Logistica(sscc, new BigDecimal("24.000"), "Uno",
                "Central - A-01")));
    }

    private CompositorEtiquetas.Compuesta componer(ContenidoEtiqueta contenido, SimbologiaEtiqueta simbologia,
                                                   PlantillaGs1 plantilla) {
        return compositor.sesion(1L, simbologia, plantilla).componer(contenido);
    }

    /** El detector de Data Matrix de ZXing necesita solo el recuadro del símbolo. */
    private String leer(CompositorEtiquetas.Compuesta compuesta, BarcodeFormat formato, int desde, int alto) throws Exception {
        var completa = ImageIO.read(new ByteArrayInputStream(impresor.imagen(compuesta.etiqueta(), FormatoImagen.PNG)));
        int y = compuesta.etiqueta().puntos(desde);
        boolean matriz = formato == BarcodeFormat.DATA_MATRIX;
        var imagen = completa.getSubimage(matriz ? compuesta.etiqueta().puntos(4) : 8, y,
                matriz ? compuesta.etiqueta().puntos(30) : completa.getWidth() - 16,
                Math.min(compuesta.etiqueta().puntos(alto), completa.getHeight() - y - 8));
        int[] pixeles = imagen.getRGB(0, 0, imagen.getWidth(), imagen.getHeight(), null, 0, imagen.getWidth());
        var pistas = new EnumMap<DecodeHintType, Object>(DecodeHintType.class);
        pistas.put(DecodeHintType.TRY_HARDER, Boolean.TRUE);
        pistas.put(DecodeHintType.POSSIBLE_FORMATS, List.of(formato));
        return new MultiFormatReader().decode(new BinaryBitmap(new HybridBinarizer(
                new RGBLuminanceSource(imagen.getWidth(), imagen.getHeight(), pixeles))), pistas).getText();
    }

    @Test
    void elCodigoInternoVaEnCode128ConElTextoLimpioParaLaImpresora() {
        var compuesta = componer(contenedor(SSCC), null, null);

        String zpl = impresor.zpl(compuesta.etiqueta());

        assertEquals("INV00000001", compuesta.valorCodificado());
        assertTrue(zpl.startsWith("^XA") && zpl.strip().endsWith("^XZ"));
        assertTrue(zpl.contains("^BC"));
        assertTrue(zpl.contains("^FDINV00000001^FS"));
        assertTrue(zpl.contains("^FDBodega: Central ? n^FS"));
    }

    @Test
    void elQrLlevaElEnlaceSalvoQueLaEmpresaNoLoQuiera() throws Exception {
        var conEnlace = componer(contenedor(SSCC), SimbologiaEtiqueta.QR, null);
        String enlace = "https://erp.ejemplo.test/e/INV00000001?em=EMP%201";
        assertEquals(enlace, conEnlace.valorCodificado());
        assertEquals(enlace, leer(conEnlace, BarcodeFormat.QR_CODE, 13, 34));
        assertTrue(impresor.zpl(conEnlace.etiqueta()).contains("^FDINV00000001^FS"));

        var configuracion = ConfiguracionEmpresa.builder().qrComoEnlace(false).build();
        when(configuraciones.findByEmpresaId(1L)).thenReturn(Optional.of(configuracion));
        var soloCodigo = componer(contenedor(SSCC), SimbologiaEtiqueta.QR, null);
        assertEquals("INV00000001", soloCodigo.valorCodificado());
        assertTrue(impresor.zpl(soloCodigo.etiqueta()).contains("^FDQA,INV00000001^FS"));
    }

    @Test
    void unCode128LargoEnsanchaLaEtiqueta() {
        String codigo = "A".repeat(80);
        var compuesta = componer(new ContenidoEtiqueta("UBICACION", 1L, codigo, "A", "B", List.of()), null, null);

        assertTrue(compuesta.etiqueta().anchoMm() > 100);
        assertTrue(impresor.zpl(compuesta.etiqueta()).contains("^BC"));
    }

    @Test
    void gs1ImprimeGtinVencimientoYLoteEnLosTresFormatos() throws Exception {
        var compuesta = componer(contenedor(SSCC), SimbologiaEtiqueta.GS1_128, null);

        assertEquals("(01)07501234567893(17)271231(10)A12", compuesta.valorCodificado());
        assertTrue(impresor.zpl(compuesta.etiqueta()).contains("^BC"));
        assertTrue(new String(impresor.imagen(compuesta.etiqueta(), FormatoImagen.SVG), StandardCharsets.UTF_8)
                .contains(">(01)07501234567893(17)271231(10)A12</text>"));
        assertEquals("01075012345678931727123110A12", leer(compuesta, BarcodeFormat.CODE_128, 13, 24));
    }

    @Test
    void itf14YDataMatrixGs1SeLeen() throws Exception {
        var itf = componer(contenedor(SSCC), SimbologiaEtiqueta.ITF_14, null);
        assertEquals(GTIN, itf.valorCodificado());
        assertEquals(GTIN, leer(itf, BarcodeFormat.ITF, 19, 8));
        assertTrue(impresor.zpl(itf.etiqueta()).contains("^B2"));

        var matriz = componer(contenedor(SSCC), SimbologiaEtiqueta.GS1_DATA_MATRIX, null);
        assertTrue(impresor.zpl(matriz.etiqueta()).contains("^BX"));
        assertTrue(leer(matriz, BarcodeFormat.DATA_MATRIX, 15, 30).contains("0107501234567893"));
    }

    @Test
    void plantillasDeLoteYLogistica() throws Exception {
        var lote = componer(contenedor(SSCC), null, PlantillaGs1.LOTE_GS1);
        assertEquals(SimbologiaEtiqueta.GS1_128, lote.simbologia());
        assertTrue(impresor.zpl(lote.etiqueta()).contains("^FDGTIN 07501234567893^FS"));

        var logistica = componer(contenedor(SSCC), null, PlantillaGs1.LOGISTICA_GS1);
        String zpl = impresor.zpl(logistica.etiqueta());
        assertEquals("(00)" + SSCC, logistica.valorCodificado());
        assertTrue(zpl.contains("^FD24^FS"));
        assertTrue(zpl.contains("^FD(00)" + SSCC + "^FS"));
        assertEquals("00" + SSCC, leer(logistica, BarcodeFormat.CODE_128, 122, 26));
    }

    @Test
    void sinGtinOSinSsccSeExplicaQueHacer() {
        when(productos.gtin(1L, 800L)).thenReturn(Optional.empty());

        for (var simbologia : List.of(SimbologiaEtiqueta.GS1_128, SimbologiaEtiqueta.ITF_14,
                SimbologiaEtiqueta.GS1_DATA_MATRIX)) {
            var error = assertThrows(ProductoSinGtinException.class, () -> componer(contenedor(SSCC), simbologia, null));
            assertEquals("El producto no tiene GTIN; usa Code 128", error.getMessage());
        }
        assertThrows(ProductoSinGtinException.class, () -> componer(contenedor(SSCC), null, PlantillaGs1.LOTE_GS1));
        assertThrows(SsccNoDisponibleException.class,
                () -> componer(contenedor(null), null, PlantillaGs1.LOGISTICA_GS1));
        var sinGtin = componer(contenedor(SSCC), null, PlantillaGs1.LOGISTICA_GS1);
        assertFalse(impresor.zpl(sinGtin.etiqueta()).contains("CONTENIDO"));
    }

    @Test
    void lasEtiquetasGs1NoAplicanAUbicacionesYElLotePreguntaUnaVezPorProducto() {
        var ubicacion = new ContenidoEtiqueta("UBICACION", 1L, "U-1", "U-1", "", List.of());
        assertThrows(OperacionInvalidaException.class, () -> componer(ubicacion, SimbologiaEtiqueta.GS1_128, null));
        assertThrows(OperacionInvalidaException.class,
                () -> componer(contenedor(SSCC), SimbologiaEtiqueta.QR, PlantillaGs1.LOTE_GS1));

        var sesion = compositor.sesion(1L, SimbologiaEtiqueta.GS1_128, null);
        var etiquetas = List.of(sesion.componer(contenedor(SSCC)).etiqueta(), sesion.componer(contenedor(SSCC)).etiqueta());

        assertEquals(2, impresor.zpl(etiquetas).split("\\^XA", -1).length - 1);
        verify(productos, times(1)).gtin(1L, 800L);
    }
}
