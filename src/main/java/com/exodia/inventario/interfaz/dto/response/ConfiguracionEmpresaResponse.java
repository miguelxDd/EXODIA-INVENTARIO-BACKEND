package com.exodia.inventario.interfaz.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

@Schema(description = "Respuesta de configuracion de empresa")
public record ConfiguracionEmpresaResponse(
    @Schema(description = "ID") Long id,
    @Schema(description = "ID de la empresa") Long empresaId,
    @Schema(description = "Horas de expiracion de reserva") Integer expiracionReservaHoras,
    @Schema(description = "Dias de alerta de vencimiento") Integer diasAlertaVencimiento,
    @Schema(description = "Prefijo para codigos de barras") String barcodePrefijo,
    @Schema(description = "Longitud del padding del barcode") Integer barcodeLongitudPadding,
    @Schema(description = "Politica de salida") String politicaSalida,
    @Schema(description = "Fecha de modificacion") OffsetDateTime modificadoEn,
    @Schema(description = "Dias para el semaforo critico de vencimiento") Integer diasAlertaCritica,
    @Schema(description = "Se permite vender lotes vencidos") Boolean venderVencidos,
    @Schema(description = "Se puede reutilizar un codigo de barras en la recepcion") Boolean reusarCodigo,
    @Schema(description = "Se reserva el stock al confirmar un traslado") Boolean reservarTraslados,
    @Schema(description = "Los QR de contenedor, ubicacion, nodo y lote abren el ERP") Boolean qrComoEnlace,
    @Schema(description = "Prefijo GS1 registrado en Configuracion; solo lectura") String prefijoGs1,
    @Schema(description = "Metodo de costeo; hoy solo PROMEDIO_PONDERADO") String metodoCosto,
    @Schema(description = "NUNCA, SIEMPRE o SOBRE_UMBRAL") String ajusteAprobacion,
    @Schema(description = "Umbral de aprobacion en unidades base") BigDecimal ajusteUmbralUnidades,
    @Schema(description = "Umbral de aprobacion por valor") BigDecimal ajusteUmbralValor
) {}
