package com.exodia.inventario.interfaz.dto.request;

import com.exodia.inventario.aplicacion.acceso.EnAlcance;
import com.exodia.inventario.domain.enums.RecursoBodega;
import io.swagger.v3.oas.annotations.media.Schema;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.util.List;

@Schema(description = "Filtros comunes de las listas de documentos; todos son opcionales")
public record FiltroDocumentoRequest(
    @Schema(description = "Uno o varios estados") List<String> estado,
    @Schema(description = "Bodega; en transferencias, origen o destino") @EnAlcance(RecursoBodega.BODEGA) Long bodegaId,
    @Schema(description = "Bodega de origen, solo transferencias") Long bodegaOrigenId,
    @Schema(description = "Bodega de destino, solo transferencias") Long bodegaDestinoId,
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) @Schema(description = "Desde esta fecha") LocalDate desde,
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) @Schema(description = "Hasta esta fecha") LocalDate hasta,
    @Schema(description = "Parte del numero del documento") String numero
) {
    public static FiltroDocumentoRequest ninguno() {
        return new FiltroDocumentoRequest(null, null, null, null, null, null, null);
    }
}
