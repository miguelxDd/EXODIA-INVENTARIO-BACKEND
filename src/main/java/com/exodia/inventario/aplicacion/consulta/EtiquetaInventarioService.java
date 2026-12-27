package com.exodia.inventario.aplicacion.consulta;

import com.exodia.inventario.domain.enums.PlantillaGs1;
import com.exodia.codigos.FormatoImagen;
import com.exodia.inventario.domain.enums.SimbologiaEtiqueta;
import com.exodia.inventario.domain.enums.TipoAlcance;
import com.exodia.inventario.interfaz.dto.request.EtiquetaLoteRequest;
import com.exodia.inventario.interfaz.dto.response.EtiquetaResponse;

public interface EtiquetaInventarioService {

    EtiquetaResponse generarEtiquetaContenedor(Long empresaId, Long contenedorId, SimbologiaEtiqueta simbologia,
                                               PlantillaGs1 plantilla);

    EtiquetaResponse generarEtiquetaUbicacion(Long empresaId, Long ubicacionId, SimbologiaEtiqueta simbologia);

    EtiquetaResponse generarEtiquetaNodo(Long empresaId, Long nodoId, SimbologiaEtiqueta simbologia);

    ImagenEtiqueta generarImagenContenedor(Long empresaId, Long contenedorId, FormatoImagen formato,
                                           SimbologiaEtiqueta simbologia, PlantillaGs1 plantilla);

    ImagenEtiqueta generarImagenUbicacion(Long empresaId, Long ubicacionId, FormatoImagen formato,
                                          SimbologiaEtiqueta simbologia);

    ImagenEtiqueta generarImagenNodo(Long empresaId, Long nodoId, FormatoImagen formato, SimbologiaEtiqueta simbologia);

    ImagenEtiqueta generarImagen(Long empresaId, TipoAlcance tipo, Long id, FormatoImagen formato,
                                 SimbologiaEtiqueta simbologia, PlantillaGs1 plantilla);

    EtiquetaResponse generarEtiqueta(Long empresaId, TipoAlcance tipo, Long id, SimbologiaEtiqueta simbologia,
                                     PlantillaGs1 plantilla);

    /** Etiquetas ZPL concatenadas, una por elemento, para impresoras Zebra. */
    String generarLoteZpl(Long empresaId, EtiquetaLoteRequest request);

    default EtiquetaResponse generarEtiquetaContenedor(Long empresaId, Long contenedorId) {
        return generarEtiquetaContenedor(empresaId, contenedorId, SimbologiaEtiqueta.CODE_128, null);
    }

    default EtiquetaResponse generarEtiquetaUbicacion(Long empresaId, Long ubicacionId) {
        return generarEtiquetaUbicacion(empresaId, ubicacionId, SimbologiaEtiqueta.CODE_128);
    }

    default ImagenEtiqueta generarImagenContenedor(Long empresaId, Long contenedorId, FormatoImagen formato) {
        return generarImagenContenedor(empresaId, contenedorId, formato, SimbologiaEtiqueta.CODE_128, null);
    }

    default ImagenEtiqueta generarImagenUbicacion(Long empresaId, Long ubicacionId, FormatoImagen formato) {
        return generarImagenUbicacion(empresaId, ubicacionId, formato, SimbologiaEtiqueta.CODE_128);
    }

    com.exodia.inventario.interfaz.dto.response.EtiquetasBodegaResponse resumenBodega(Long empresaId, Long bodegaId);

    /** La salida se pide solo cuando ya no puede fallar la composición. */
    void escribirBodegaZpl(Long empresaId, Long bodegaId,
                           com.exodia.inventario.domain.enums.SimbologiaEtiqueta simbologia, boolean incluirNodos,
                           boolean incluirUbicaciones, java.util.function.Supplier<java.io.Writer> salida);
}
