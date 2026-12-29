package com.exodia.inventario.aplicacion.acceso;

import com.exodia.inventario.domain.enums.RecursoBodega;
import com.exodia.inventario.domain.politica.PoliticaAlcanceBodegas;
import com.exodia.inventario.repository.acceso.BodegaDeRecursoRepository;
import com.exodia.sesion.autorizacion.FueraDeAlcanceException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class AlcanceBodegas {

    /** Ninguna bodega tiene este id: un usuario sin bodegas filtra por él y no ve nada. */
    private static final long NINGUNA = -1;

    private final PoliticaAlcanceBodegas politica;
    private final BodegaDeRecursoRepository recursos;

    /** Las bodegas por las que hay que filtrar una consulta; vacío significa sin filtro. */
    public Set<Long> acotar(long empresaId, Collection<Long> pedidas) {
        Optional<Set<Long>> permitidas = politica.bodegasPermitidas(empresaId);
        if (permitidas.isEmpty()) return Set.copyOf(pedidas);
        var visibles = permitidas.get().stream()
                .filter(id -> pedidas.isEmpty() || pedidas.contains(id))
                .collect(Collectors.toSet());
        return visibles.isEmpty() ? Set.of(NINGUNA) : visibles;
    }

    public Set<Long> visibles(long empresaId) {
        return acotar(empresaId, Set.of());
    }

    public Set<Long> pedida(long empresaId, Long bodegaId) {
        return acotar(empresaId, bodegaId == null ? Set.of() : Set.of(bodegaId));
    }

    public void exigirBodega(long empresaId, Long bodegaId) {
        politica.bodegasPermitidas(empresaId).ifPresent(permitidas -> {
            if (!permitidas.contains(bodegaId)) throw new FueraDeAlcanceException();
        });
    }

    public void exigir(long empresaId, RecursoBodega recurso, Object referencia) {
        if (referencia != null) exigirTodos(empresaId, recurso, List.of(referencia));
    }

    public void exigirTodos(long empresaId, RecursoBodega recurso, Collection<?> referencias) {
        var buscadas = referencias.stream().filter(Objects::nonNull).toList();
        if (buscadas.isEmpty()) return;
        politica.bodegasPermitidas(empresaId).ifPresent(permitidas ->
                recursos.de(empresaId, recurso, buscadas).values().forEach(suyas -> {
                    boolean permitida = recurso.bastaUna()
                            ? suyas.stream().anyMatch(permitidas::contains)
                            : permitidas.containsAll(suyas);
                    if (!permitida) throw new FueraDeAlcanceException();
                }));
    }

    public void exigirTodaLaEmpresa() {
        if (!politica.abarcaTodaLaEmpresa()) throw new FueraDeAlcanceException();
    }

    public void exigirBodegaNueva(long empresaId, Long sucursalId) {
        if (!politica.permiteBodegaNueva(empresaId, sucursalId)) throw new FueraDeAlcanceException();
    }
}
