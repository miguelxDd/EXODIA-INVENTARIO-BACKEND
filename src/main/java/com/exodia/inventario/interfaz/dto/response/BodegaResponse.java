package com.exodia.inventario.interfaz.dto.response;

import java.math.BigDecimal;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Datos de una bodega")
public record BodegaResponse(
    @Schema(description = "ID de la bodega") Long id,
    @Schema(description = "Codigo de la bodega") String codigo,
    @Schema(description = "Nombre de la bodega") String nombre,
    @Schema(description = "Direccion") String direccion,
    @Schema(description = "Ciudad") String ciudad,
    @Schema(description = "Pais") String pais,
    @Schema(description = "Es de producto terminado") Boolean esProductoTerminado,
    @Schema(description = "Es de consignacion") Boolean esConsignacion,
    @Schema(description = "ID de la ubicacion standby") Long ubicacionStandbyId,
    @Schema(description = "Latitud geografica WGS84") BigDecimal latitud,
    @Schema(description = "Longitud geografica WGS84") BigDecimal longitud,
    @Schema(description = "Proveedor de mapa: GOOGLE, OSM") String mapProvider,
    @Schema(description = "Place ID del proveedor de mapa") String mapPlaceId,
    @Schema(description = "Capacidad en metros cuadrados") BigDecimal capacidadAreaM2,
    @Schema(description = "Capacidad en metros cubicos") BigDecimal capacidadVolumenM3,
    @Schema(description = "Capacidad de carga en kilogramos") BigDecimal capacidadPesoKg,
    @Schema(description = "Numero de muelles o puertas de carga") Integer muellesCarga,
    @Schema(description = "Telefono de contacto") String telefono,
    @Schema(description = "Correo electronico de contacto") String email,
    @Schema(description = "Nombre del responsable") String contactoResponsable,
    @Schema(description = "Horario de operacion") String horarioOperacion,
    @Schema(description = "Regimen de temperatura") String regimenTemperatura,
    @Schema(description = "Tipo de operacion") String tipoOperacion,
    @Schema(description = "Codigo impreso en la etiqueta de la bodega") String codigoBarras,
    @Schema(description = "Sucursal de la bodega") SucursalBodegaResponse sucursal,
    @Schema(description = "false si está desactivada") Boolean activo
) {
    public BodegaResponse conSucursal(SucursalBodegaResponse valor) {
        return new BodegaResponse(id, codigo, nombre, direccion, ciudad, pais, esProductoTerminado, esConsignacion,
                ubicacionStandbyId, latitud, longitud, mapProvider, mapPlaceId, capacidadAreaM2, capacidadVolumenM3,
                capacidadPesoKg, muellesCarga, telefono, email, contactoResponsable, horarioOperacion,
                regimenTemperatura, tipoOperacion, codigoBarras, valor, activo);
    }
}
