package com.exodia.inventario.aplicacion.comando;

import com.exodia.inventario.interfaz.dto.request.CrearRecepcionRequest;
import com.exodia.inventario.interfaz.dto.response.RecepcionResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * Servicio de recepcion de inventario.
 * Orquesta: crea contenedores, genera barcodes, registra operaciones
 * en el kardex y publica evento de inventario recibido.
 */
public interface RecepcionService {

    /** Operación con la que se guarda la clave de idempotencia de una recepción. */
    String COMANDO = "RECEPCION";

    /**
     * Crea una recepcion completa con todas sus lineas.
     * Por cada linea: crea contenedor, genera barcode, crea operacion RECEPCION.
     *
     * @param empresaId    ID de la empresa
     * @param claveComando Idempotency-Key del comando; deriva la clave hacia el documento de origen
     * @param request      datos de la recepcion
     * @return recepcion creada con sus lineas
     */
    RecepcionResponse crear(Long empresaId, String claveComando, CrearRecepcionRequest request);

    /**
     * Obtiene una recepcion por su ID.
     *
     * @param empresaId   ID de la empresa
     * @param recepcionId ID de la recepcion
     * @return recepcion con sus lineas
     */
    RecepcionResponse obtenerPorId(Long empresaId, Long recepcionId);

    /**
     * Lista recepciones por empresa, paginado.
     *
     * @param empresaId ID de la empresa
     * @param pageable  paginacion
     * @return pagina de recepciones
     */
    Page<RecepcionResponse> listarPorEmpresa(Long empresaId,
            com.exodia.inventario.interfaz.dto.request.FiltroDocumentoRequest filtro, Pageable pageable);
}
