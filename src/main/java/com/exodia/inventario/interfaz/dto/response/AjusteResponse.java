package com.exodia.inventario.interfaz.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.OffsetDateTime;
import java.util.List;

@Schema(description = "Datos de un ajuste de inventario")
public record AjusteResponse(
    @Schema(description = "ID del ajuste") Long id,
    @Schema(description = "Numero de ajuste") String numeroAjuste,
    @Schema(description = "ID de la bodega") Long bodegaId,
    @Schema(description = "Codigo del tipo de ajuste") String tipoAjusteCodigo,
    @Schema(description = "Nombre del tipo de ajuste") String tipoAjusteNombre,
    @Schema(description = "Motivo del ajuste") String motivo,
    @Schema(description = "Estado") String estado,
    @Schema(description = "Lineas del ajuste") List<AjusteLineaResponse> lineas,
    @Schema(description = "Fecha de creacion") OffsetDateTime creadoEn,
    @Schema(description = "Contenedor y lote de donde salio cada linea; solo en salidas por venta")
    List<AsignacionSalidaResponse> asignaciones,
    @Schema(description = "Motivo de ajuste del catalogo") Long motivoAjusteId,
    @Schema(description = "Nombre del motivo de ajuste") String motivoAjusteNombre,
    @Schema(description = "Usuario que lo registró; nulo si no hubo usuario") Long creadoPor,
    @Schema(description = "Versión; se envía al aprobar o rechazar") Long version,
    @Schema(description = "Usuario que pidió el ajuste; no puede resolverlo") Long solicitadoPor,
    @Schema(description = "Usuario que lo aprobó o rechazó") Long resueltoPor,
    @Schema(description = "Fecha de aprobación o rechazo") OffsetDateTime resueltoEn,
    @Schema(description = "Motivo del rechazo") String motivoRechazo,
    @Schema(description = "Constancia de que lo aprobó sin segunda firma el administrador del sistema") String notaAprobacion
) {
    public AjusteResponse(Long id, String numeroAjuste, Long bodegaId, String tipoAjusteCodigo,
                          String tipoAjusteNombre, String motivo, String estado, List<AjusteLineaResponse> lineas,
                          OffsetDateTime creadoEn) {
        this(id, numeroAjuste, bodegaId, tipoAjusteCodigo, tipoAjusteNombre, motivo, estado, lineas, creadoEn,
                null, null, null, null, null, null, null, null, null, null);
    }

    public AjusteResponse conAsignaciones(List<AsignacionSalidaResponse> detalle) {
        return new AjusteResponse(id, numeroAjuste, bodegaId, tipoAjusteCodigo, tipoAjusteNombre, motivo, estado,
                lineas, creadoEn, detalle, motivoAjusteId, motivoAjusteNombre, creadoPor,
                version, solicitadoPor, resueltoPor, resueltoEn, motivoRechazo,
                notaAprobacion);
    }
}
