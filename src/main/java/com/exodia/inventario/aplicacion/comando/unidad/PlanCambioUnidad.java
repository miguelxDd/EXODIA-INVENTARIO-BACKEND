package com.exodia.inventario.aplicacion.comando.unidad;

import com.exodia.inventario.domain.modelo.contenedor.Contenedor;
import com.exodia.inventario.domain.modelo.extension.MaximoMinimo;
import com.exodia.inventario.domain.vo.BloqueoCambio;
import com.exodia.inventario.interfaz.dto.response.ResumenCambioUnidadResponse;

import java.math.BigDecimal;
import java.util.List;

/** Lo que hará el cambio, calculado igual para simular, preparar y aplicar. */
public record PlanCambioUnidad(List<Conversion> contenedores, List<Regla> maximos, BigDecimal ultimoCosto,
                               List<BloqueoCambio> bloqueos, ResumenCambioUnidadResponse resumen) {

    /** {@code importe} es lo que sale y vuelve a entrar; es nulo en un contenedor sin saldo. */
    public record Conversion(Contenedor contenedor, BigDecimal cantidadAnterior, BigDecimal cantidadNueva,
                             BigDecimal precioNuevo, BigDecimal importe) {}

    public record Regla(MaximoMinimo regla, BigDecimal minimo, BigDecimal maximo, BigDecimal reorden,
                        BigDecimal verificado) {}
}
