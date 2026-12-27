package com.exodia.inventario.interfaz.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

@Schema(description = "Datos para crear una ubicacion colgada de un nodo de la estructura")
public record CrearUbicacionEnNodoRequest(
        @Size(max = 50) @Schema(description = "Codigo de la ubicacion; por defecto el codigo del nodo y la posicion") String codigo,
        @Size(max = 200) @Schema(description = "Nombre; por defecto el codigo") String nombre,
        @Size(max = 100) @Schema(description = "Codigo de barras; por defecto codigo de la bodega y codigo de la ubicacion") String codigoBarras,
        @Schema(description = "GENERAL, STANDBY, TEMPORAL, RECEPCION o PRODUCCION") String tipoUbicacion,
        @Size(max = 20) @Schema(description = "Posicion en el nivel; obligatoria si no se indica el codigo") String posicion,
        @Schema(description = "Tipo de zona funcional") String tipoZona,
        @Size(max = 20) @Schema(description = "Ambiente") String ambiente,
        @DecimalMin("0.0") @Schema(description = "Ancho en cm") BigDecimal anchoCm,
        @DecimalMin("0.0") @Schema(description = "Alto en cm") BigDecimal altoCm,
        @DecimalMin("0.0") @Schema(description = "Profundidad en cm") BigDecimal profundidadCm,
        @DecimalMin("0.0") @Schema(description = "Volumen maximo en m3") BigDecimal volumenMaximoM3,
        @DecimalMin("0.0") @Schema(description = "Peso maximo en kg") BigDecimal pesoMaximoKg,
        @Schema(description = "Admite picking") Boolean permitePicking,
        @Schema(description = "Admite reservas") Boolean permiteReserva,
        @Schema(description = "Admite cuarentena") Boolean permiteCuarentena,
    @jakarta.validation.constraints.Positive @Schema(description = "Contenedores con existencias que admite") Integer maximoContenedores
) {}
