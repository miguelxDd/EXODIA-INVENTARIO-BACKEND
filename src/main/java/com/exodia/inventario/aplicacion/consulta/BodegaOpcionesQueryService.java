package com.exodia.inventario.aplicacion.consulta;

import com.exodia.inventario.aplicacion.acceso.AlcanceBodegas;
import com.exodia.inventario.domain.modelo.catalogo.Bodega;
import com.exodia.inventario.domain.vo.Sucursal;
import com.exodia.inventario.infraestructura.integracion.EstructuraEmpresa;
import com.exodia.inventario.interfaz.dto.response.BodegaOpcionResponse;
import com.exodia.inventario.repository.catalogo.BodegaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class BodegaOpcionesQueryService {

    private final BodegaRepository bodegas;
    private final AlcanceBodegas alcance;
    private final EstructuraEmpresa estructura;

    /**
     * Con {@code destinoTraslado}, todas las activas: se puede enviar a una bodega que no se opera.
     * Con {@code paraAlcance}, todas sin mirar la sucursal activa, para quien asigna alcances a otros.
     */
    @Transactional
    public List<BodegaOpcionResponse> opciones(long empresaId, boolean destinoTraslado, boolean paraAlcance) {
        if (paraAlcance) alcance.exigirTodaLaEmpresa();
        Set<Long> visibles = destinoTraslado || paraAlcance ? Set.of() : alcance.visibles(empresaId);
        var activas = bodegas.findByEmpresaIdAndActivoTrue(empresaId).stream()
                .filter(b -> visibles.isEmpty() || visibles.contains(b.getId()))
                .sorted(Comparator.comparing(Bodega::getCodigo))
                .toList();
        Long casaMatriz = activas.stream().anyMatch(b -> b.getSucursalId() == null)
                ? estructura.vista(empresaId, Set.of()).casaMatriz().map(Sucursal::id).orElse(null) : null;
        return activas.stream()
                .map(b -> new BodegaOpcionResponse(b.getId(), b.getCodigo(), b.getNombre(),
                        b.getSucursalId() == null ? casaMatriz : b.getSucursalId()))
                .toList();
    }
}
