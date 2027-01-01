package com.exodia.inventario.interfaz.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDate;

@Schema(description = "Stock de un contenedor en la consulta consolidada")
public record ContenedorConsolidadoResponse(
        Long contenedorId, String codigoBarras, Long productoId, Long proveedorId, Long unidadId, Long bodegaId,
        Long ubicacionId, @CampoDeCosto BigDecimal precioUnitario, String numeroLote, LocalDate fechaVencimiento,
        String estadoCodigo, BigDecimal stockCantidad, BigDecimal cantidadReservada, BigDecimal cantidadDisponible,
        @CampoDeCosto @Schema(description = "Saldo por precio unitario") BigDecimal valor,
        @Schema(description = "SKU; vacio si Catalogo no responde") String productoSku,
        @Schema(description = "Nombre; vacio si Catalogo no responde") String productoNombre,
        @Schema(description = "SSCC; vacio si la empresa no tenia prefijo GS1 al crear el contenedor") String sscc,
        SalidasContenedorResponse salidas,
        @Schema(description = "Proveedor dueño si es consignación; nulo si es propio") Long consignanteId
) {}
