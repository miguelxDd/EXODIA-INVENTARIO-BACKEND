package com.exodia.inventario.interfaz.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

@Schema(description = "Lo que la pantalla necesita saber antes de registrar una merma")
public record EvaluacionMermaResponse(
    @Schema(description = "Contenedor") Long contenedorId,
    @Schema(description = "Codigo de barras") String contenedorCodigo,
    @Schema(description = "Producto") Long productoId,
    @Schema(description = "Unidad") Long unidadId,
    @Schema(description = "Bodega") Long bodegaId,
    @Schema(description = "Ubicacion actual") Long ubicacionId,
    @Schema(description = "Codigo de la ubicacion actual") String ubicacionCodigo,
    @Schema(description = "Numero de lote") String numeroLote,
    @Schema(description = "Disponible (sin reservas)") BigDecimal disponible,
    @Schema(description = "Regla de merma aplicada; vacio si no hay") Long configMermaId,
    @Schema(description = "Porcentaje permitido; vacio sin limite") BigDecimal porcentajeMaximo,
    @Schema(description = "Cantidad maxima permitida; vacio sin limite") BigDecimal cantidadMaxima,
    @Schema(description = "Merma anterior que bloquea por frecuencia") OffsetDateTime bloqueadaPorMermaDe,
    @Schema(description = "La empresa exige apartar antes de dar de baja") boolean exigeApartar,
    @Schema(description = "Apartado pendiente de este contenedor") BigDecimal pendienteApartado,
    @Schema(description = "Ubicacion de merma por defecto de la bodega") Long ubicacionMermaId,
    @Schema(description = "Codigo de la ubicacion de merma") String ubicacionMermaCodigo
) {}
