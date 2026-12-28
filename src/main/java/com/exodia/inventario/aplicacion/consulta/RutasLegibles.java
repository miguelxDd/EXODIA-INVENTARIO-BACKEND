package com.exodia.inventario.aplicacion.consulta;

import com.exodia.inventario.aplicacion.consulta.alcance.RutasDeUbicacion;
import com.exodia.inventario.interfaz.dto.response.ExistenciasAlcanceResponse.Tramo;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Ruta con nombres de cada ubicación, aunque esté desactivada. */
@Component
@RequiredArgsConstructor
public class RutasLegibles {

    private final RutasDeUbicacion rutas;

    @Transactional(readOnly = true)
    public Map<Long, List<Tramo>> de(Collection<Long> ubicacionIds) {
        return rutas.de(ubicacionIds.stream().filter(Objects::nonNull).distinct().toList()).entrySet().stream()
                .collect(Collectors.toMap(Map.Entry::getKey, e -> e.getValue().stream()
                        .map(t -> new Tramo(t.tipo(), t.id(), t.codigo(), t.nombre())).toList()));
    }

    @Transactional(readOnly = true)
    public <T> List<T> anotar(List<T> filas, Function<T, Long> ubicacion, BiFunction<T, List<Tramo>, T> conRuta) {
        var porId = de(filas.stream().map(ubicacion).toList());
        return filas.stream()
                .map(f -> ubicacion.apply(f) == null ? f : conRuta.apply(f, porId.get(ubicacion.apply(f))))
                .toList();
    }
}
