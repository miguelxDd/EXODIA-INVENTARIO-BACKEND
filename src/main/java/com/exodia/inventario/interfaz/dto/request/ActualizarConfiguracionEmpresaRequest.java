package com.exodia.inventario.interfaz.dto.request;

import com.exodia.inventario.domain.enums.ModoAprobacionAjuste;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

@Schema(description = "Peticion para actualizar configuracion de empresa")
public record ActualizarConfiguracionEmpresaRequest(
    @Schema(description = "Horas de expiracion de reserva") @Min(1) Integer expiracionReservaHoras,
    @Schema(description = "Dias de alerta de vencimiento") @Min(1) Integer diasAlertaVencimiento,
    @Schema(description = "Prefijo para codigos de barras") @Size(min = 1, max = 20) String barcodePrefijo,
    @Schema(description = "Longitud del padding del barcode") @Min(1) Integer barcodeLongitudPadding,
    @Schema(description = "Politica de salida: FEFO o FIFO") @Size(min = 1, max = 20) String politicaSalida,
    @Schema(description = "Dias para el semaforo critico de vencimiento") @Min(1) Integer diasAlertaCritica,
    @Schema(description = "Permite que la seleccion automatica y las ventas tomen lotes vencidos") Boolean venderVencidos,
    @Schema(description = "Permite recibir de nuevo sobre un codigo de barras existente") Boolean reusarCodigo,
    @Schema(description = "Aparta el stock de origen al confirmar un traslado") Boolean reservarTraslados,
    @Schema(description = "Los QR de las etiquetas llevan el enlace al ERP") Boolean qrComoEnlace,
    @Schema(description = "Solo PROMEDIO_PONDERADO") String metodoCosto,
    @Schema(description = "Ajustes que esperan aprobacion. Al enviarlo, los dos umbrales se reemplazan")
    ModoAprobacionAjuste ajusteAprobacion,
    @Schema(description = "Unidades base a partir de las cuales, superadas, el ajuste espera aprobacion")
    @DecimalMin("0") @Digits(integer = 12, fraction = 6) BigDecimal ajusteUmbralUnidades,
    @Schema(description = "Valor a partir del cual, superado, el ajuste espera aprobacion")
    @DecimalMin("0") @Digits(integer = 12, fraction = 6) BigDecimal ajusteUmbralValor
) {
    public ActualizarConfiguracionEmpresaRequest(Integer expiracionReservaHoras, Integer diasAlertaVencimiento,
            String barcodePrefijo, Integer barcodeLongitudPadding, String politicaSalida,
            Integer diasAlertaCritica, Boolean venderVencidos) {
        this(expiracionReservaHoras, diasAlertaVencimiento, barcodePrefijo, barcodeLongitudPadding, politicaSalida,
                diasAlertaCritica, venderVencidos, null, null, null, null, null, null, null);
    }
}
