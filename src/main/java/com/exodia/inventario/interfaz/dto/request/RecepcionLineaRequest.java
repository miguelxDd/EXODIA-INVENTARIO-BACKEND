package com.exodia.inventario.interfaz.dto.request;

import com.exodia.inventario.aplicacion.acceso.EnAlcance;
import com.exodia.inventario.domain.enums.RecursoBodega;
import jakarta.validation.constraints.Pattern;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

@Schema(description = "Linea de recepcion")
public record RecepcionLineaRequest(
    @NotNull @Schema(description = "ID del producto") Long productoId,
    @NotNull @Schema(description = "ID de la unidad") Long unidadId,
    @Schema(description = "ID de la ubicacion destino; vacio usa la de recibo de la bodega") @EnAlcance(RecursoBodega.UBICACION) Long ubicacionId,
    @NotNull @Positive @Schema(description = "Cantidad a recibir") BigDecimal cantidad,
    @Schema(description = "Cantidad de merma detectada en recepcion") @Positive BigDecimal cantidadMerma,
    @Schema(description = "Precio unitario") BigDecimal precioUnitario,
    @Size(max = 100) @Schema(description = "Numero de lote") String numeroLote,
    @Schema(description = "Fecha de vencimiento") LocalDate fechaVencimiento,
    @Schema(description = "ID del proveedor de la linea (override del header)") Long proveedorId,
    @Size(max = 100) @Schema(description = "Codigo de barras existente, o el propio con codigoNuevo") String codigoBarras,
    @Schema(description = "El codigoBarras es nuevo: crea el contenedor con el") Boolean codigoNuevo,
    @Size(max = 100) @Schema(description = "Numero de serie") String numeroSerie,
    @Schema(description = "Marca") Long marcaId,
    @Schema(description = "Obsoleto: use paisOrigenCodigo", deprecated = true) Long origenId,
    @Size(max = 500) @Schema(description = "Informacion de garantia") String infoGarantia,
    @Schema(description = "Aplica la merma sugerida si no se envia cantidadMerma") Boolean aplicarMermaSugerida,
    // Solo se valida el formato: la lista CAT-020 es de Catálogo y el país no detiene una recepción.
    @Pattern(regexp = "[A-Z]{2}", message = "paisOrigenCodigo debe ser el código CAT-020 de dos letras")
    @Schema(description = "País de origen, código CAT-020 (ej. SV)") String paisOrigenCodigo
) {
    public RecepcionLineaRequest(Long productoId, Long unidadId, Long ubicacionId, BigDecimal cantidad,
                                 BigDecimal cantidadMerma, BigDecimal precioUnitario, String numeroLote,
                                 LocalDate fechaVencimiento, Long proveedorId, String codigoBarras) {
        this(productoId, unidadId, ubicacionId, cantidad, cantidadMerma, precioUnitario, numeroLote,
                fechaVencimiento, proveedorId, codigoBarras, null, null, null, null, null, null, null);
    }
}
