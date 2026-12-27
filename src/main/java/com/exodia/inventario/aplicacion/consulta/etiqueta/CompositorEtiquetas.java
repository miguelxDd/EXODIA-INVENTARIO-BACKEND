package com.exodia.inventario.aplicacion.consulta.etiqueta;

import com.exodia.codigos.NivelCorreccion;
import com.exodia.codigos.SolicitudCodigo;
import com.exodia.codigos.etiqueta.Etiqueta;
import com.exodia.codigos.etiqueta.PlantillaLogisticaGs1;
import com.exodia.codigos.etiqueta.PlantillaLoteGs1;
import com.exodia.codigos.etiqueta.PlantillaTituloYCodigo;
import com.exodia.codigos.exception.CodigoInvalidoException;
import com.exodia.codigos.gs1.CadenaGs1;
import com.exodia.inventario.domain.enums.PlantillaGs1;
import com.exodia.inventario.domain.enums.SimbologiaEtiqueta;
import com.exodia.inventario.exception.OperacionInvalidaException;
import com.exodia.inventario.exception.ProductoSinGtinException;
import com.exodia.inventario.exception.SsccNoDisponibleException;
import com.exodia.inventario.infraestructura.integracion.ProductoAdapter;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Lleva el contenido de Inventario a las plantillas de la biblioteca de códigos. */
@Component
@RequiredArgsConstructor
public class CompositorEtiquetas {

    private static final double ANCHO_MM = 100;
    private static final double PUNTOS_POR_MM = 203 / 25.4;

    private final ProductoAdapter productos;
    private final EnlaceQr enlaces;

    public record Compuesta(Etiqueta etiqueta, SimbologiaEtiqueta simbologia, String valorCodificado) {
    }

    /** Una sesión compone varias etiquetas preguntando a Catálogo una sola vez por producto. */
    public Sesion sesion(Long empresaId, SimbologiaEtiqueta simbologia, PlantillaGs1 plantilla) {
        return new Sesion(empresaId, simbologia, plantilla);
    }

    public class Sesion {
        private final Long empresaId;
        private final SimbologiaEtiqueta pedida;
        private final PlantillaGs1 plantilla;
        private final Map<Long, Optional<String>> gtins = new HashMap<>();

        private Sesion(Long empresaId, SimbologiaEtiqueta pedida, PlantillaGs1 plantilla) {
            this.empresaId = empresaId;
            this.pedida = pedida;
            this.plantilla = plantilla;
        }

        public Compuesta componer(ContenidoEtiqueta contenido) {
            SimbologiaEtiqueta simbologia = simbologia();
            if ((plantilla != null || simbologia.requiereGtin()) && contenido.trazable() == null) {
                throw new OperacionInvalidaException("Las etiquetas GS1 solo aplican a contenedores y lotes");
            }
            try {
                if (plantilla == PlantillaGs1.LOTE_GS1) return lote(contenido.trazable(), simbologia);
                if (plantilla == PlantillaGs1.LOGISTICA_GS1) return logistica(contenido.trazable());
                return tituloYCodigo(contenido, simbologia);
            } catch (CodigoInvalidoException e) {
                throw new OperacionInvalidaException("Codigo no imprimible como " + simbologia + ": " + e.getMessage());
            }
        }

        private SimbologiaEtiqueta simbologia() {
            if (plantilla == null) return SimbologiaEtiqueta.oPorDefecto(pedida);
            SimbologiaEtiqueta elegida = pedida == null ? SimbologiaEtiqueta.GS1_128 : pedida;
            boolean admitida = elegida == SimbologiaEtiqueta.GS1_128
                    || plantilla == PlantillaGs1.LOTE_GS1 && elegida == SimbologiaEtiqueta.GS1_DATA_MATRIX;
            if (!admitida) {
                throw new OperacionInvalidaException("La plantilla " + plantilla.parametro() + " no admite " + elegida);
            }
            return elegida;
        }

        private Optional<String> gtin(Long productoId) {
            return gtins.computeIfAbsent(productoId, id -> productos.gtin(empresaId, id));
        }

        private String gtinObligatorio(Long productoId) {
            return gtin(productoId).orElseThrow(ProductoSinGtinException::new);
        }

        private Compuesta lote(ContenidoEtiqueta.Trazable datos, SimbologiaEtiqueta simbologia) {
            String gtin = gtinObligatorio(datos.productoId());
            var etiqueta = new PlantillaLoteGs1(ANCHO_MM, 50, 203, simbologia.getBiblioteca(), Clock.systemDefaultZone())
                    .componer(new PlantillaLoteGs1.Datos(gtin, datos.lote(), datos.vencimiento(), datos.producto()));
            return new Compuesta(etiqueta, simbologia, cadena(gtin, datos).legible());
        }

        private Compuesta logistica(ContenidoEtiqueta.Trazable datos) {
            var logistica = datos.logistica();
            if (logistica == null) {
                throw new SsccNoDisponibleException(
                        "Un lote no tiene SSCC; imprime la etiqueta logística desde un contenedor");
            }
            if (logistica.sscc() == null) {
                throw new SsccNoDisponibleException("El contenedor no tiene SSCC: la empresa necesita un prefijo GS1 "
                        + "registrado antes de crearlo; usa Code 128");
            }
            var etiqueta = new PlantillaLogisticaGs1().componer(new PlantillaLogisticaGs1.Datos(logistica.sscc(),
                    gtin(datos.productoId()).orElse(null), unidades(logistica.cantidad()), datos.lote(),
                    datos.vencimiento(), logistica.origen(), logistica.destino()));
            return new Compuesta(etiqueta, SimbologiaEtiqueta.GS1_128,
                    CadenaGs1.nueva().sscc(logistica.sscc()).legible());
        }

        private Compuesta tituloYCodigo(ContenidoEtiqueta contenido, SimbologiaEtiqueta simbologia) {
            List<String> detalles = contenido.detalles();
            String valor = contenido.codigoBarras();
            String junto = contenido.codigoBarras();
            if (simbologia == SimbologiaEtiqueta.QR && contenido.enlazable()) {
                valor = enlaces.contenido(empresaId, valor);
            } else if (simbologia == SimbologiaEtiqueta.ITF_14) {
                valor = gtinObligatorio(contenido.trazable().productoId());
            } else if (simbologia.requiereGtin()) {
                valor = cadena(gtinObligatorio(contenido.trazable().productoId()), contenido.trazable()).legible();
                if (!simbologia.getBiblioteca().lineal()) {
                    detalles = new ArrayList<>(detalles);
                    detalles.add(valor);
                }
            }
            var etiqueta = new PlantillaTituloYCodigo(ancho(valor, simbologia), 203)
                    .componer(new PlantillaTituloYCodigo.Datos(contenido.titulo(), contenido.subtitulo(),
                            solicitud(valor, simbologia), detalles, junto));
            return new Compuesta(etiqueta, simbologia, valor);
        }
    }

    private static SolicitudCodigo solicitud(String valor, SimbologiaEtiqueta simbologia) {
        var solicitud = SolicitudCodigo.de(valor, simbologia.getBiblioteca());
        return simbologia == SimbologiaEtiqueta.QR ? solicitud.conCorreccion(NivelCorreccion.Q) : solicitud;
    }

    private static CadenaGs1 cadena(String gtin, ContenidoEtiqueta.Trazable datos) {
        CadenaGs1 cadena = CadenaGs1.nueva().gtin(gtin);
        if (datos.vencimiento() != null) cadena = cadena.vencimiento(datos.vencimiento());
        if (datos.lote() != null && !datos.lote().isBlank()) cadena = cadena.lote(datos.lote());
        return cadena;
    }

    /** Un Code 128 largo ensancha la etiqueta en lugar de quedar sin imprimir. */
    private static double ancho(String valor, SimbologiaEtiqueta simbologia) {
        if (simbologia != SimbologiaEtiqueta.CODE_128) return ANCHO_MM;
        int modulos = 11 * (valor.length() + 2) + 13 + 20;
        return Math.max(ANCHO_MM, Math.ceil(modulos / PUNTOS_POR_MM) + 8);
    }

    private static Long unidades(BigDecimal cantidad) {
        if (cantidad == null || cantidad.signum() <= 0 || cantidad.stripTrailingZeros().scale() > 0
                || cantidad.compareTo(BigDecimal.valueOf(99_999_999)) > 0) {
            return null;
        }
        return cantidad.longValueExact();
    }
}
