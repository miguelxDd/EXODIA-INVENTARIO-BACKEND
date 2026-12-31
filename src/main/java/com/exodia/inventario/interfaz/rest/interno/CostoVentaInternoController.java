package com.exodia.inventario.interfaz.rest.interno;

import com.exodia.inventario.aplicacion.consulta.CostoDeVentaQueryService;
import com.exodia.inventario.aplicacion.consulta.FuentesReporteQueryService;
import com.exodia.inventario.interfaz.dto.response.ApiResponse;
import com.exodia.inventario.interfaz.dto.response.CostoDeVentaResponse;
import com.exodia.sesion.EmpresaActual;
import com.exodia.sesion.autorizacion.RequiereAccion;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.ZoneId;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/interno/v1/valorizacion")
@RequiredArgsConstructor
@Tag(name = "Costo para Ventas")
public class CostoVentaInternoController {
    private final CostoDeVentaQueryService costos;
    private final FuentesReporteQueryService fuentes;

    @RequiereAccion("inventario.costo.consultar")
    @GetMapping("/costos-venta")
    @Operation(summary = "Costo de salida por venta y producto")
    public ApiResponse<List<CostoDeVentaResponse>> costosDeVenta(@EmpresaActual Long empresaId,
            @RequestParam @Size(min = 1, max = 100) List<Long> ventaIds) {
        return ApiResponse.exitoso(costos.deVentas(empresaId, ventaIds));
    }

    @RequiereAccion("inventario.costo.consultar")
    @GetMapping("/costo-promedio")
    @Operation(summary = "Costo promedio de un producto en unidad base, a hoy")
    public ApiResponse<CostoPromedio> promedio(@EmpresaActual Long empresaId, @RequestParam @Positive Long productoId) {
        var costo = fuentes.corte(empresaId, LocalDate.now(ZoneId.of("America/El_Salvador")), null, productoId, null, 0, 1, false)
                .contenido().stream().map(e -> e.costoUnitario()).findFirst().orElse(null);
        return ApiResponse.exitoso(new CostoPromedio(productoId, costo));
    }

    public record CostoPromedio(Long productoId, BigDecimal costoUnitario) {}
}
