package com.exodia.inventario.interfaz.dto.request;

import com.exodia.inventario.aplicacion.acceso.EnAlcance;
import com.exodia.inventario.domain.enums.RecursoBodega;
import com.exodia.inventario.domain.enums.SimbologiaEtiqueta;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "Seleccion de etiquetas para imprimir en lote: ids sueltos y/o todo lo que cuelga de un nodo")
public record EtiquetaLoteRequest(
        @Schema(description = "Nodos de la estructura") @EnAlcance(RecursoBodega.NODO) List<Long> nodoIds,
        @Schema(description = "Ubicaciones") @EnAlcance(RecursoBodega.UBICACION) List<Long> ubicacionIds,
        @Schema(description = "Nodo raiz: se incluyen el y todo lo que cuelga de el") @EnAlcance(RecursoBodega.NODO) Long raizNodoId,
        @Schema(description = "Con raiz: incluir nodos; true por defecto") Boolean incluirNodos,
        @Schema(description = "Con raiz: incluir ubicaciones; true por defecto") Boolean incluirUbicaciones,
        @Schema(description = "CODE_128 (por defecto) o QR; los contenedores admiten ademas GS1_128, ITF_14 y GS1_DATA_MATRIX") SimbologiaEtiqueta simbologia,
        @Schema(description = "Contenedores") @EnAlcance(RecursoBodega.CONTENEDOR) List<Long> contenedorIds,
        @Schema(description = "Todos los contenedores de una recepcion") @EnAlcance(RecursoBodega.RECEPCION) Long recepcionId
) {
    public EtiquetaLoteRequest(List<Long> nodoIds, List<Long> ubicacionIds, Long raizNodoId, Boolean incluirNodos,
                               Boolean incluirUbicaciones, SimbologiaEtiqueta simbologia) {
        this(nodoIds, ubicacionIds, raizNodoId, incluirNodos, incluirUbicaciones, simbologia, null, null);
    }
}
