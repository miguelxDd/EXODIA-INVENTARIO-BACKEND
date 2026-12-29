package com.exodia.inventario.interfaz.dto.request;

import com.exodia.inventario.aplicacion.acceso.EnAlcance;
import com.exodia.inventario.domain.enums.RecursoBodega;
import java.math.BigDecimal;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(description = "Datos para crear una ubicacion")
public record CrearUbicacionRequest(
    @NotNull @Schema(description = "ID de la bodega") @EnAlcance(RecursoBodega.BODEGA) Long bodegaId,
    @Size(max = 50) @Schema(description = "Codigo unico; vacio se sugiere con el nodo y la posicion") String codigo,
    @Size(max = 200) @Schema(description = "Nombre; vacio usa el codigo sugerido") String nombre,
    @Size(max = 100) @Schema(description = "Codigo de barras de la ubicacion") String codigoBarras,
    @Schema(description = "Tipo de ubicacion: GENERAL, STANDBY, TEMPORAL, RECEPCION, PRODUCCION") String tipoUbicacion,
    @Size(max = 30) @Schema(description = "Zona de almacenamiento") String zona,
    @Size(max = 30) @Schema(description = "Subzona dentro de la zona") String subzona,
    @Size(max = 20) @Schema(description = "Identificador de pasillo") String pasillo,
    @Size(max = 20) @Schema(description = "Identificador de estante") String estante,
    @Size(max = 20) @Schema(description = "Nivel o piso del estante") String nivel,
    @Size(max = 20) @Schema(description = "Posicion en el nivel") String posicion,
    @Schema(description = "Tipo de zona: GENERAL, PICKING, RESERVA, CUARENTENA, DEVOLUCIONES, RECIBO, DESPACHO, MERMA, BULK") String tipoZona,
    @Size(max = 20) @Schema(description = "Ambiente: SECO, REFRIGERADO, CONGELADO, CONTROLADO") String ambiente,
    @DecimalMin("0.0") @Schema(description = "Ancho fisico en centimetros") BigDecimal anchoCm,
    @DecimalMin("0.0") @Schema(description = "Alto fisico en centimetros") BigDecimal altoCm,
    @DecimalMin("0.0") @Schema(description = "Profundidad fisica en centimetros") BigDecimal profundidadCm,
    @DecimalMin("0.0") @Schema(description = "Volumen maximo admisible en metros cubicos") BigDecimal volumenMaximoM3,
    @DecimalMin("0.0") @Schema(description = "Peso maximo admisible en kilogramos") BigDecimal pesoMaximoKg,
    @Schema(description = "Admite operaciones de picking") Boolean permitePicking,
    @Schema(description = "Admite reservas de inventario") Boolean permiteReserva,
    @Schema(description = "Puede alojar stock en cuarentena") Boolean permiteCuarentena,
    @Schema(description = "Nodo de la estructura del que cuelga; sus zona, pasillo, estante y nivel se derivan de el. Sin nodo, una ruta en texto busca o crea los nodos") @EnAlcance(RecursoBodega.NODO) Long nodoId,
    @jakarta.validation.constraints.Positive @Schema(description = "Contenedores con existencias que admite") Integer maximoContenedores,
    @Schema(description = "Confirma crear los nodos que falten de la ruta en texto") Boolean crearNodos
) {
    public CrearUbicacionRequest(Long bodegaId, String codigo, String nombre, String codigoBarras, String tipoUbicacion, String zona, String subzona, String pasillo, String estante, String nivel, String posicion, String tipoZona, String ambiente, BigDecimal anchoCm, BigDecimal altoCm, BigDecimal profundidadCm, BigDecimal volumenMaximoM3, BigDecimal pesoMaximoKg, Boolean permitePicking, Boolean permiteReserva, Boolean permiteCuarentena, Long nodoId) {
        this(bodegaId, codigo, nombre, codigoBarras, tipoUbicacion, zona, subzona, pasillo, estante, nivel, posicion, tipoZona, ambiente, anchoCm, altoCm, profundidadCm, volumenMaximoM3, pesoMaximoKg, permitePicking, permiteReserva, permiteCuarentena, nodoId, null, null);
    }

    public CrearUbicacionRequest(Long bodegaId, String codigo, String nombre, String codigoBarras, String tipoUbicacion, String zona, String subzona, String pasillo, String estante, String nivel, String posicion, String tipoZona, String ambiente, BigDecimal anchoCm, BigDecimal altoCm, BigDecimal profundidadCm, BigDecimal volumenMaximoM3, BigDecimal pesoMaximoKg, Boolean permitePicking, Boolean permiteReserva, Boolean permiteCuarentena, Long nodoId, Integer maximoContenedores) {
        this(bodegaId, codigo, nombre, codigoBarras, tipoUbicacion, zona, subzona, pasillo, estante, nivel, posicion, tipoZona, ambiente, anchoCm, altoCm, profundidadCm, volumenMaximoM3, pesoMaximoKg, permitePicking, permiteReserva, permiteCuarentena, nodoId, maximoContenedores, null);
    }
}
