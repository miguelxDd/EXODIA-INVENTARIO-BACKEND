package com.exodia.inventario.interfaz.dto.request;

import com.exodia.inventario.aplicacion.acceso.EnAlcance;
import com.exodia.inventario.domain.enums.RecursoBodega;
import java.math.BigDecimal;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;

@Schema(description = "Datos para actualizar una bodega")
public record ActualizarBodegaRequest(
    @Size(max = 200) @Schema(description = "Nombre de la bodega") String nombre,
    @Size(max = 500) @Schema(description = "Direccion de la bodega") String direccion,
    @Size(max = 100) @Schema(description = "Ciudad") String ciudad,
    @Size(max = 100) @Schema(description = "Pais") String pais,
    @Schema(description = "Es bodega de producto terminado") Boolean esProductoTerminado,
    @Schema(description = "Es bodega de consignacion") Boolean esConsignacion,
    @DecimalMin("-90.0") @DecimalMax("90.0") @Schema(description = "Latitud geografica WGS84") BigDecimal latitud,
    @DecimalMin("-180.0") @DecimalMax("180.0") @Schema(description = "Longitud geografica WGS84") BigDecimal longitud,
    @Size(max = 20) @Schema(description = "Proveedor de mapa: GOOGLE, OSM") String mapProvider,
    @Size(max = 200) @Schema(description = "Place ID del proveedor de mapa") String mapPlaceId,
    @DecimalMin("0.0") @Schema(description = "Capacidad en metros cuadrados") BigDecimal capacidadAreaM2,
    @DecimalMin("0.0") @Schema(description = "Capacidad en metros cubicos") BigDecimal capacidadVolumenM3,
    @DecimalMin("0.0") @Schema(description = "Capacidad de carga en kilogramos") BigDecimal capacidadPesoKg,
    @Schema(description = "Numero de muelles o puertas de carga") Integer muellesCarga,
    @Size(max = 30) @Schema(description = "Telefono de contacto") String telefono,
    @Email @Size(max = 200) @Schema(description = "Correo electronico de contacto") String email,
    @Size(max = 200) @Schema(description = "Nombre del responsable") String contactoResponsable,
    @Size(max = 200) @Schema(description = "Horario de operacion (ej: Lun-Vie 08:00-17:00)") String horarioOperacion,
    @Size(max = 20) @Schema(description = "Regimen de temperatura: SECO, REFRIGERADO, CONGELADO, CONTROLADO") String regimenTemperatura,
    @Size(max = 30) @Schema(description = "Tipo de operacion: ALMACENAMIENTO, DISTRIBUCION, PRODUCCION, MIXTA") String tipoOperacion,
    @Schema(description = "Ubicacion de standby; debe ser de la misma bodega") @EnAlcance(RecursoBodega.UBICACION) Long ubicacionStandbyId,
    @Positive @Schema(description = "Sucursal; cambiar una ya asignada exige la bodega vacía") Long sucursalId,
    @Schema(description = "Campos opcionales a vaciar (dirección, ciudad, coordenadas, mapa, capacidades, muelles, contacto y horario); latitud y longitud van juntas y la ubicación de standby no se vacía") java.util.Set<String> limpiar
) {}
