package com.exodia.inventario.aplicacion.consulta;

import com.exodia.codigos.FormatoImagen;
import com.exodia.inventario.domain.enums.SimbologiaEtiqueta;
import com.exodia.inventario.domain.enums.TipoAlcance;
import com.exodia.inventario.interfaz.dto.request.EtiquetaLoteRequest;
import com.exodia.inventario.interfaz.dto.response.EtiquetaResponse;

public interface EtiquetaInventarioService {

    EtiquetaResponse generarEtiquetaContenedor(Long empresaId, Long contenedorId, SimbologiaEtiqueta simbologia);

    EtiquetaResponse generarEtiquetaUbicacion(Long empresaId, Long ubicacionId, SimbologiaEtiqueta simbologia);

    EtiquetaResponse generarEtiquetaNodo(Long empresaId, Long nodoId, SimbologiaEtiqueta simbologia);

    ImagenEtiqueta generarImagenContenedor(Long empresaId, Long contenedorId, FormatoImagen formato,
                                           SimbologiaEtiqueta simbologia);

    ImagenEtiqueta generarImagenUbicacion(Long empresaId, Long ubicacionId, FormatoImagen formato,
                                          SimbologiaEtiqueta simbologia);

    ImagenEtiqueta generarImagenNodo(Long empresaId, Long nodoId, FormatoImagen formato, SimbologiaEtiqueta simbologia);

    /** Etiquetas ZPL concatenadas, una por elemento, para impresoras Zebra. */
    ImagenEtiqueta generarImagen(Long empresaId, TipoAlcance tipo, Long id, FormatoImagen formato,
                                 SimbologiaEtiqueta simbologia);

    EtiquetaResponse generarEtiqueta(Long empresaId, TipoAlcance tipo, Long id, SimbologiaEtiqueta simbologia);

    String generarLoteZpl(Long empresaId, EtiquetaLoteRequest request);

    default EtiquetaResponse generarEtiquetaContenedor(Long empresaId, Long contenedorId) {
        return generarEtiquetaContenedor(empresaId, contenedorId, SimbologiaEtiqueta.CODE_128);
    }

    default EtiquetaResponse generarEtiquetaUbicacion(Long empresaId, Long ubicacionId) {
        return generarEtiquetaUbicacion(empresaId, ubicacionId, SimbologiaEtiqueta.CODE_128);
    }

    default ImagenEtiqueta generarImagenContenedor(Long empresaId, Long contenedorId, FormatoImagen formato) {
        return generarImagenContenedor(empresaId, contenedorId, formato, SimbologiaEtiqueta.CODE_128);
    }

    default ImagenEtiqueta generarImagenUbicacion(Long empresaId, Long ubicacionId, FormatoImagen formato) {
        return generarImagenUbicacion(empresaId, ubicacionId, formato, SimbologiaEtiqueta.CODE_128);
    }
}
