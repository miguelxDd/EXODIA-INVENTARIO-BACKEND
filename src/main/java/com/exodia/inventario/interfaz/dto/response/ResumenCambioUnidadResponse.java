package com.exodia.inventario.interfaz.dto.response;

import java.math.BigDecimal;
import java.util.List;

public record ResumenCambioUnidadResponse(
        List<Contenedor> contenedores,
        BigDecimal costoUnitarioAntes,
        BigDecimal costoUnitarioDespues,
        BigDecimal valorTotalAntes,
        BigDecimal valorTotalDespues,
        List<MaximoMinimo> maximosMinimos,
        List<String> etiquetas) {

    public record Contenedor(Long contenedorId, String codigoBarras, BigDecimal cantidadAntes,
                             BigDecimal cantidadDespues) {}

    public record MaximoMinimo(Long bodegaId, BigDecimal minimoAntes, BigDecimal minimoDespues,
                               BigDecimal maximoAntes, BigDecimal maximoDespues, BigDecimal reordenAntes,
                               BigDecimal reordenDespues) {}
}
