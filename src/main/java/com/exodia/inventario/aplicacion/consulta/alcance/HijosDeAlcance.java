package com.exodia.inventario.aplicacion.consulta.alcance;

import com.exodia.inventario.domain.enums.TipoAlcance;
import com.exodia.inventario.domain.modelo.catalogo.Ubicacion;
import com.exodia.inventario.domain.modelo.estructura.NodoEstructura;
import com.exodia.inventario.domain.servicio.ArbolEstructura;
import com.exodia.inventario.repository.catalogo.UbicacionRepository;
import com.exodia.inventario.repository.estructura.NodoEstructuraRepository;
import com.exodia.inventario.repository.projection.SaldoUbicacion;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Set;

@Component
@RequiredArgsConstructor
class HijosDeAlcance {

    private final NodoEstructuraRepository nodos;
    private final UbicacionRepository ubicaciones;

    /** Nodos y ubicaciones que cuelgan directamente de un nodo, o de la bodega si {@code nodoId} es nulo. */
    List<Alcance.Hijo> deEstructura(Long empresaId, Long bodegaId, Long nodoId, List<SaldoUbicacion> saldos) {
        List<NodoEstructura> arbolBodega = nodos.findByEmpresaIdAndBodegaIdAndActivoTrue(empresaId, bodegaId);
        ArbolEstructura arbol = new ArbolEstructura(arbolBodega);
        var hijos = new ArrayList<Alcance.Hijo>();
        arbolBodega.stream()
                .filter(n -> Objects.equals(n.getPadre() == null ? null : n.getPadre().getId(), nodoId))
                .sorted(Comparator.comparing(NodoEstructura::getOrden).thenComparing(NodoEstructura::getCodigo))
                .forEach(n -> {
                    Set<Long> subarbol = arbol.subarbol(n.getId());
                    hijos.add(Alcance.Hijo.de(TipoAlcance.valueOf(n.getTipo().name()), n.getId(), n.getCodigo(),
                            n.getCodigoBarras(), n.getNombre(),
                            saldos.stream().filter(s -> s.nodoId() != null && subarbol.contains(s.nodoId())).toList()));
                });
        ubicaciones.findByBodegaIdAndActivoTrue(bodegaId).stream()
                .filter(u -> Objects.equals(u.getNodo() == null ? null : u.getNodo().getId(), nodoId))
                .sorted(Comparator.comparing(Ubicacion::getCodigo))
                .forEach(u -> hijos.add(deUbicacion(u, saldos)));
        return hijos;
    }

    List<Alcance.Hijo> ubicacionesConExistencia(List<SaldoUbicacion> saldos) {
        return ubicaciones.findAllById(saldos.stream().map(SaldoUbicacion::ubicacionId).distinct().toList()).stream()
                .sorted(Comparator.comparing((Ubicacion u) -> u.getBodega().getId()).thenComparing(Ubicacion::getCodigo))
                .map(u -> deUbicacion(u, saldos))
                .toList();
    }

    private Alcance.Hijo deUbicacion(Ubicacion u, List<SaldoUbicacion> saldos) {
        return Alcance.Hijo.de(TipoAlcance.UBICACION, u.getId(), u.getCodigo(), u.getCodigoBarras(), u.getNombre(),
                saldos.stream().filter(s -> s.ubicacionId() == u.getId()).toList());
    }
}
