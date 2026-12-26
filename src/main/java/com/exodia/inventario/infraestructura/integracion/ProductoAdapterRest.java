package com.exodia.inventario.infraestructura.integracion;

import com.exodia.inventario.exception.OperacionInvalidaException;
import com.exodia.sesion.ClienteErp;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Component
public class ProductoAdapterRest implements ProductoAdapter {
    private final ClienteErp catalogo;

    public ProductoAdapterRest(Environment entorno) {
        catalogo = new ClienteErp(entorno, "CATALOGO_BASE_URL", 8084);
    }

    @Override
    public void verificar(Long empresaId, List<Referencia> lineas, Set<Long> proveedores) {
        var ids = lineas.stream().map(Referencia::productoId).collect(Collectors.toSet());
        var respuesta = catalogo.enviar(empresaId, "/api/v1/validaciones/productos",
                new Consulta(ids, proveedores), Response.class);
        if (!respuesta.exito() || respuesta.datos() == null) throw new ClienteErp.Fallo(503);
        var productos = new HashMap<Long, Producto>();
        for (Producto p : respuesta.datos()) {
            if (p == null || p.unidadBaseId() == null || p.manejaLote() == null || p.manejaVencimiento() == null
                    || productos.put(p.id(), p) != null) throw new ClienteErp.Fallo(503);
        }
        if (!productos.keySet().equals(ids)) throw new ClienteErp.Fallo(503);
        for (Referencia linea : lineas) {
            Producto p = productos.get(linea.productoId());
            if (linea.unidadId() != null && !p.unidadBaseId().equals(linea.unidadId())) {
                throw new OperacionInvalidaException("La unidad no coincide con la unidad base del producto " + p.id());
            }
            if (linea.recepcion() && p.manejaLote() && !linea.tieneLote()) {
                throw new OperacionInvalidaException("El producto " + p.id() + " requiere lote");
            }
            if (linea.recepcion() && p.manejaVencimiento() && !linea.tieneVencimiento()) {
                throw new OperacionInvalidaException("El producto " + p.id() + " requiere fecha de vencimiento");
            }
        }
    }

    @Override
    public Map<Long, Ficha> describir(Long empresaId, Set<Long> productoIds) {
        try {
            var respuesta = catalogo.enviar(empresaId, "/api/v1/validaciones/productos",
                    new Consulta(productoIds, Set.of()), Response.class);
            if (!respuesta.exito() || respuesta.datos() == null) return Map.of();
            return respuesta.datos().stream().filter(p -> p.sku() != null && p.nombre() != null)
                    .collect(Collectors.toMap(Producto::id, p -> new Ficha(p.sku(), p.nombre())));
        } catch (RuntimeException e) {
            return Map.of();
        }
    }

    record Consulta(Set<Long> productos, Set<Long> proveedores) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Response(boolean exito, List<Producto> datos) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Producto(Long id, Long unidadBaseId, Boolean manejaLote, Boolean manejaVencimiento,
                    String sku, String nombre) {}
}
