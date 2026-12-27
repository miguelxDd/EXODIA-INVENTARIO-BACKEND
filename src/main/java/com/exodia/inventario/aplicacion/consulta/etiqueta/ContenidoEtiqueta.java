package com.exodia.inventario.aplicacion.consulta.etiqueta;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * @param enlazable si su QR puede llevar el enlace al ERP
 * @param trazable  datos para las etiquetas GS1; nulo si no es un lote ni un contenedor
 */
public record ContenidoEtiqueta(String tipo, Long id, String codigoBarras, String titulo, String subtitulo,
                                List<String> detalles, boolean enlazable, Trazable trazable) {

    public ContenidoEtiqueta(String tipo, Long id, String codigoBarras, String titulo, String subtitulo,
                             List<String> detalles) {
        this(tipo, id, codigoBarras, titulo, subtitulo, detalles, true, null);
    }

    /** {@code logistica} es nula en los lotes: solo un contenedor es una unidad logística. */
    public record Trazable(Long productoId, String producto, String lote, LocalDate vencimiento, Logistica logistica) {
    }

    public record Logistica(String sscc, BigDecimal cantidad, String origen, String destino) {
    }
}
