package com.exodia.inventario.interfaz.dto.request;

import com.exodia.inventario.aplicacion.acceso.EnAlcance;
import com.exodia.inventario.domain.enums.RecursoBodega;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

@Schema(description = "Datos para recibir una transferencia")
public record RecibirTransferenciaRequest(
    @NotNull @Schema(description = "ID de la ubicacion destino en la bodega destino") @EnAlcance(RecursoBodega.UBICACION) Long ubicacionDestinoId,
    @NotEmpty @Valid @Schema(description = "Contenedores a recibir") List<RecepcionContenedorRequest> contenedores,
    @Schema(description = "Motivo; lo exige entrar o salir de cuarentena si el traslado no lo trae") String comentarios
) {
    public RecibirTransferenciaRequest(Long ubicacionDestinoId, List<RecepcionContenedorRequest> contenedores) {
        this(ubicacionDestinoId, contenedores, null);
    }

    @Schema(description = "Contenedor a recibir en la transferencia")
    public record RecepcionContenedorRequest(
        @NotNull @Schema(description = "ID del contenedor a recibir") Long contenedorId,
        @Schema(description = "Cantidad recibida (si difiere de la despachada)") java.math.BigDecimal cantidadRecibida
    ) {}
}
