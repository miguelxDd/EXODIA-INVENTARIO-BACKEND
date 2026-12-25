package com.exodia.inventario.aplicacion.consulta;

import com.exodia.codigos.FormatoImagen;
import com.exodia.inventario.interfaz.dto.response.EtiquetaResponse;

public interface EtiquetaInventarioService {

    EtiquetaResponse generarEtiquetaContenedor(Long empresaId, Long contenedorId);

    EtiquetaResponse generarEtiquetaUbicacion(Long empresaId, Long ubicacionId);

    ImagenEtiqueta generarImagenContenedor(Long empresaId, Long contenedorId, FormatoImagen formato);

    ImagenEtiqueta generarImagenUbicacion(Long empresaId, Long ubicacionId, FormatoImagen formato);
}
