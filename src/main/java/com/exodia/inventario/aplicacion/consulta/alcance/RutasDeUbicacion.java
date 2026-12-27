package com.exodia.inventario.aplicacion.consulta.alcance;

import com.exodia.inventario.repository.catalogo.UbicacionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Rutas completas, ubicacion incluida; requiere una transaccion abierta. */
@Component
@RequiredArgsConstructor
public class RutasDeUbicacion {

    private final UbicacionRepository ubicaciones;

    public Map<Long, List<Alcance.Tramo>> de(Collection<Long> ubicacionIds) {
        return ubicaciones.findAllById(ubicacionIds).stream().collect(Collectors.toMap(u -> u.getId(), u -> {
            var ruta = new ArrayList<>(RutaAlcance.hasta(u));
            ruta.add(RutaAlcance.tramo(u));
            return ruta;
        }));
    }
}
