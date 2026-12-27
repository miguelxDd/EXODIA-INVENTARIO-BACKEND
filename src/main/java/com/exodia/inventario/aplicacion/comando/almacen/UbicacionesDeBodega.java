package com.exodia.inventario.aplicacion.comando.almacen;

import com.exodia.inventario.domain.enums.UbicacionPorDefecto;
import com.exodia.inventario.domain.modelo.almacen.BodegaDefectos;
import com.exodia.inventario.domain.modelo.catalogo.Ubicacion;
import com.exodia.inventario.repository.almacen.BodegaDefectosRepository;
import com.exodia.inventario.repository.catalogo.UbicacionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/** La ubicación por defecto de cada propósito: la elegida si aún sirve; si no, la primera que corresponda. */
@Component
@RequiredArgsConstructor
public class UbicacionesDeBodega {

    private final BodegaDefectosRepository defectos;
    private final UbicacionRepository ubicaciones;

    public record Eleccion(Long configuradaId, Ubicacion efectiva, boolean automatica) {
    }

    public Eleccion elegir(Long bodegaId, UbicacionPorDefecto proposito) {
        Long configurada = defectos.findByBodegaId(bodegaId).map(BodegaDefectos::getUbicaciones)
                .map(m -> m.get(proposito)).orElse(null);
        List<Ubicacion> activas = ubicaciones.findByBodegaIdAndActivoTrue(bodegaId).stream()
                .sorted(Comparator.comparing(Ubicacion::getId)).toList();
        Optional<Ubicacion> propia = activas.stream()
                .filter(u -> u.getId().equals(configurada) && admite(proposito, u)).findFirst();
        if (propia.isPresent()) {
            return new Eleccion(configurada, propia.get(), false);
        }
        Ubicacion automatica = activas.stream().filter(u -> u.getTipoZona() == proposito.zona()).findFirst()
                .or(() -> activas.stream().filter(u -> proposito.tipos().contains(u.getTipoUbicacion())).findFirst())
                .orElse(null);
        return new Eleccion(configurada, automatica, automatica != null);
    }

    public static boolean admite(UbicacionPorDefecto proposito, Ubicacion ubicacion) {
        return ubicacion.getTipoZona() == proposito.zona() || proposito.tipos().contains(ubicacion.getTipoUbicacion());
    }
}
