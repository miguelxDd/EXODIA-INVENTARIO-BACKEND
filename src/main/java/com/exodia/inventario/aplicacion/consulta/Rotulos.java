package com.exodia.inventario.aplicacion.consulta;

import com.exodia.inventario.infraestructura.integracion.FichasProducto;
import com.exodia.inventario.infraestructura.integracion.ProductoAdapter;
import com.exodia.inventario.repository.catalogo.UnidadRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Set;

@Component
@RequiredArgsConstructor
public class Rotulos {

    private final ProductoAdapter productos;
    private final UnidadRepository unidades;

    private final FichasProducto fichas;

    public String producto(Long empresaId, Long productoId) {
        var ficha = productos.describir(empresaId, Set.of(productoId)).get(productoId);
        if (ficha == null) ficha = fichas.buscar(empresaId, productoId).orElse(null);
        return ficha == null || ficha.sku() == null ? "producto sin datos de Catálogo"
                : "producto " + ficha.sku() + " · " + ficha.nombre();
    }

    public java.util.Optional<String> ficha(Long empresaId, Long productoId) {
        return java.util.Optional.ofNullable(productos.describir(empresaId, Set.of(productoId)).get(productoId))
                .map(f -> f.sku() + " · " + f.nombre());
    }

    public String unidad(Long empresaId, Long unidadId) {
        return unidades.findById(unidadId)
                .filter(u -> u.getEmpresa().getId().equals(empresaId))
                .map(u -> u.getNombre() + " (" + u.getCodigo() + ")")
                .orElse("unidad desconocida");
    }
}
