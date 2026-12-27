package com.exodia.inventario.aplicacion.comando.salida;

import com.exodia.inventario.aplicacion.comando.almacen.CatalogoTiposAlmacen;
import com.exodia.inventario.domain.enums.PrioridadZona;
import com.exodia.inventario.domain.modelo.contenedor.Contenedor;
import com.exodia.inventario.domain.politica.almacen.PoliticaZonas;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;

/** Reordena lo que ya viene en orden FEFO o FIFO según la zona y la preferencia de la empresa. */
@Component
@RequiredArgsConstructor
public class OrdenPorZona {

    private final CatalogoTiposAlmacen catalogo;
    private final PoliticaZonas zonas;

    public <T> List<T> ordenar(Long empresaId, List<T> enOrden, Function<T, Contenedor> contenedor,
                               String politicaSalida) {
        Comparator<T> porZona = Comparator.comparingInt(t -> {
            var ubicacion = contenedor.apply(t).getUbicacion();
            return zonas.de(ubicacion == null ? null : ubicacion.getTipoZona()).prioridad();
        });
        if (catalogo.prioridadZona(empresaId) == PrioridadZona.ZONA_PRIMERO) {
            return enOrden.stream().sorted(porZona).toList();
        }
        if ("FIFO".equals(politicaSalida)) {
            return enOrden;
        }
        Comparator<T> porVencimiento = Comparator.comparing(t -> contenedor.apply(t).getFechaVencimiento(),
                Comparator.nullsLast(Comparator.<LocalDate>naturalOrder()));
        return enOrden.stream().sorted(porVencimiento.thenComparing(porZona)).toList();
    }
}
