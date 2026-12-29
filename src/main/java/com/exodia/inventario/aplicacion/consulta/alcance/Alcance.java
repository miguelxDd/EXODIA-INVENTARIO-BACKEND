package com.exodia.inventario.aplicacion.consulta.alcance;

import com.exodia.inventario.domain.enums.TipoAlcance;
import com.exodia.inventario.repository.existencias.FiltroExistencias;
import com.exodia.inventario.repository.projection.SaldoUbicacion;

import java.math.BigDecimal;
import java.util.List;
import java.util.function.Function;

public record Alcance(TipoAlcance tipo, Long id, String codigo, String codigoBarras, String nombre, Long bodegaId,
                      Long productoId, List<Tramo> ruta, FiltroExistencias filtro,
                      Function<List<SaldoUbicacion>, List<Hijo>> hijos) {

    public Alcance conFiltro(FiltroExistencias acotado) {
        return new Alcance(tipo, id, codigo, codigoBarras, nombre, bodegaId, productoId, ruta, acotado, hijos);
    }

    public record Tramo(TipoAlcance tipo, Long id, String codigo, String nombre) {
    }

    public record Hijo(TipoAlcance tipo, Long id, String codigo, String codigoBarras, String nombre,
                       long contenedores, long productos, BigDecimal saldo) {

        static Hijo de(TipoAlcance tipo, Long id, String codigo, String codigoBarras, String nombre,
                       List<SaldoUbicacion> saldos) {
            return new Hijo(tipo, id, codigo, codigoBarras, nombre,
                    saldos.stream().mapToLong(SaldoUbicacion::contenedores).sum(),
                    saldos.stream().map(SaldoUbicacion::productoId).distinct().count(),
                    saldos.stream().map(SaldoUbicacion::saldo).reduce(BigDecimal.ZERO, BigDecimal::add));
        }
    }
}
