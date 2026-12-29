package com.exodia.inventario.aplicacion.acceso;

import com.exodia.inventario.domain.politica.PoliticaAlcanceBodegas;
import com.exodia.inventario.domain.vo.Sucursal;
import com.exodia.inventario.infraestructura.integracion.EstructuraEmpresa;
import com.exodia.inventario.repository.acceso.BodegaDeRecursoRepository;
import com.exodia.inventario.repository.acceso.BodegaDeRecursoRepository.BodegaEmpresa;
import com.exodia.sesion.autorizacion.Alcance.Dimension.Modo;
import com.exodia.sesion.autorizacion.AlcanceActual;
import lombok.RequiredArgsConstructor;

import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@RequiredArgsConstructor
public class PoliticaAlcanceBodegasPorDefecto implements PoliticaAlcanceBodegas {

    private final AlcanceActual alcance;
    private final BodegaDeRecursoRepository bodegas;
    private final EstructuraEmpresa estructura;

    @Override
    public Optional<Set<Long>> bodegasPermitidas(long empresaId) {
        Optional<Long> activa = alcance.sucursalActiva();
        if (abarcaTodaLaEmpresa() && activa.isEmpty()) return Optional.empty();
        var todas = bodegas.bodegas(empresaId);
        Long casaMatriz = todas.stream().anyMatch(b -> b.sucursalId() == null) ? casaMatriz(empresaId) : null;
        return Optional.of(todas.stream()
                .filter(b -> permite(b, b.sucursalId() == null ? casaMatriz : b.sucursalId(), activa))
                .map(BodegaEmpresa::id)
                .collect(Collectors.toSet()));
    }

    @Override
    public boolean abarcaTodaLaEmpresa() {
        var actual = alcance.alcance();
        return actual.sucursales().modo() != Modo.LISTA && actual.bodegas().modo() != Modo.LISTA;
    }

    @Override
    public boolean permiteBodegaNueva(long empresaId, Long sucursalId) {
        Optional<Long> activa = alcance.sucursalActiva();
        if (abarcaTodaLaEmpresa() && activa.isEmpty()) return true;
        // Con una lista de bodegas, la nueva quedaría fuera de la vista de quien la crea.
        if (alcance.alcance().bodegas().modo() == Modo.LISTA) return false;
        Long efectiva = sucursalId != null ? sucursalId : casaMatriz(empresaId);
        boolean permitida = alcance.alcance().sucursales().modo() != Modo.LISTA
                || efectiva != null && alcance.permiteSucursal(efectiva);
        return permitida && activa.map(a -> Objects.equals(a, efectiva)).orElse(true);
    }

    @Override
    public boolean permiteSucursal(long sucursalId) {
        return alcance.permiteSucursal(sucursalId);
    }

    private boolean permite(BodegaEmpresa bodega, Long sucursal, Optional<Long> activa) {
        return alcance.permiteBodega(bodega.id(), sucursal)
                && activa.map(a -> Objects.equals(a, sucursal)).orElse(true);
    }

    private Long casaMatriz(long empresaId) {
        return estructura.vista(empresaId, Set.of()).casaMatriz().map(Sucursal::id).orElse(null);
    }
}
