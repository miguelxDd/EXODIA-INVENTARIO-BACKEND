package com.exodia.inventario.interfaz.dto.response;

import java.math.BigDecimal;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Datos de una ubicacion")
public record UbicacionResponse(
    @Schema(description = "ID de la ubicacion") Long id,
    @Schema(description = "ID de la bodega") Long bodegaId,
    @Schema(description = "Codigo de la ubicacion") String codigo,
    @Schema(description = "Nombre de la ubicacion") String nombre,
    @Schema(description = "Codigo de barras") String codigoBarras,
    @Schema(description = "Tipo de ubicacion") String tipoUbicacion,
    @Schema(description = "Zona de almacenamiento") String zona,
    @Schema(description = "Subzona dentro de la zona") String subzona,
    @Schema(description = "Identificador de pasillo") String pasillo,
    @Schema(description = "Identificador de estante") String estante,
    @Schema(description = "Nivel o piso del estante") String nivel,
    @Schema(description = "Posicion en el nivel") String posicion,
    @Schema(description = "Tipo de zona funcional") String tipoZona,
    @Schema(description = "Ambiente de temperatura") String ambiente,
    @Schema(description = "Ancho fisico en centimetros") BigDecimal anchoCm,
    @Schema(description = "Alto fisico en centimetros") BigDecimal altoCm,
    @Schema(description = "Profundidad fisica en centimetros") BigDecimal profundidadCm,
    @Schema(description = "Volumen maximo admisible en metros cubicos") BigDecimal volumenMaximoM3,
    @Schema(description = "Peso maximo admisible en kilogramos") BigDecimal pesoMaximoKg,
    @Schema(description = "Admite operaciones de picking") Boolean permitePicking,
    @Schema(description = "Admite reservas de inventario") Boolean permiteReserva,
    @Schema(description = "Puede alojar stock en cuarentena") Boolean permiteCuarentena,
    @Schema(description = "Nodo de la estructura del que cuelga") Long nodoId,
    @Schema(description = "Codigo compuesto del nodo, por ejemplo Z01-P03-E02-N4") String nodoCodigo,
    @Schema(description = "Contenedores con existencias que admite; vacio sin limite") Integer maximoContenedores,
    @Schema(description = "Ruta legible del nodo") String ruta,
    @Schema(description = "False si la ubicacion esta desactivada") Boolean activo
) {}
