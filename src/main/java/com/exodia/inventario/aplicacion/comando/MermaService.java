package com.exodia.inventario.aplicacion.comando;

import com.exodia.inventario.interfaz.dto.request.CrearMermaPorProductoRequest;
import com.exodia.inventario.interfaz.dto.response.MermaPorProductoResponse;

import com.exodia.inventario.interfaz.dto.request.CrearMermaRequest;
import com.exodia.inventario.interfaz.dto.response.MermaResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface MermaService {

    MermaPorProductoResponse registrarPorProducto(Long empresaId, CrearMermaPorProductoRequest request);

    MermaResponse registrar(Long empresaId, CrearMermaRequest request);

    MermaResponse registrarAutomaticaEnRecepcion(Long empresaId,
                                                 Long contenedorId,
                                                 java.math.BigDecimal cantidadMerma,
                                                 String comentarios);

    java.math.BigDecimal sugerir(Long empresaId, Long productoId, Long bodegaId, java.math.BigDecimal cantidad);

    MermaResponse obtenerPorId(Long empresaId, Long mermaId);

    Page<MermaResponse> listarPorEmpresa(Long empresaId, Pageable pageable);
}
