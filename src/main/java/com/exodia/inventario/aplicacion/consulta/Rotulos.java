package com.exodia.inventario.aplicacion.consulta;

import com.exodia.inventario.infraestructura.integracion.ProductoAdapter;
import com.exodia.inventario.repository.catalogo.UnidadRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Set;

/** Nombres legibles para los mensajes de error; si no se conocen queda el identificador. */
@Component
@RequiredArgsConstructor
public class Rotulos {

    private final ProductoAdapter productos;
    private final UnidadRepository unidades;

    public String producto(Long empresaId, Long productoId) {
        var ficha = productos.describir(empresaId, Set.of(productoId)).get(productoId);
        return ficha == null ? "producto " + productoId : "producto " + ficha.sku() + " · " + ficha.nombre();
    }

    /** {@code SKU · nombre}; vacío si Catálogo no lo describe: en ese caso no se muestra el id. */
    public java.util.Optional<String> ficha(Long empresaId, Long productoId) {
        return java.util.Optional.ofNullable(productos.describir(empresaId, Set.of(productoId)).get(productoId))
                .map(f -> f.sku() + " · " + f.nombre());
    }

    public String unidad(Long empresaId, Long unidadId) {
        return unidades.findById(unidadId)
                .filter(u -> u.getEmpresa().getId().equals(empresaId))
                .map(u -> u.getNombre() + " (" + u.getCodigo() + ")")
                .orElse("unidad " + unidadId);
    }
}
