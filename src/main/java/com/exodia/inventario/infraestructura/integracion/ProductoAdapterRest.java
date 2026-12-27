package com.exodia.inventario.infraestructura.integracion;

import com.exodia.inventario.repository.catalogo.UnidadRepository;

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

    private final UnidadRepository unidades;

    public ProductoAdapterRest(Environment entorno, UnidadRepository unidades) {
        this.unidades = unidades;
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
            if (linea.salidaPorVenta() && "KIT".equals(p.tipo())) {
                throw new OperacionInvalidaException("El producto " + p.id()
                        + (p.sku() == null ? "" : " (" + p.sku() + " · " + p.nombre() + ")")
                        + " es un kit y no tiene existencias propias: despacha sus componentes");
            }
            if (linea.unidadId() != null && !p.unidadBaseId().equals(linea.unidadId())) {
                throw new OperacionInvalidaException("La unidad " + nombreUnidad(empresaId, linea.unidadId())
                        + " no coincide con la unidad base del producto " + p.id()
                        + (p.sku() == null ? "" : " (" + p.sku() + " · " + p.nombre() + ")")
                        + ": se esperaba " + nombreUnidad(empresaId, p.unidadBaseId()));
            }
            if (linea.recepcion() && p.manejaLote() && !linea.tieneLote()) {
                throw new OperacionInvalidaException("El producto " + p.id() + " requiere lote");
            }
            if (linea.recepcion() && p.manejaVencimiento() && !linea.tieneVencimiento()) {
                throw new OperacionInvalidaException("El producto " + p.id() + " requiere fecha de vencimiento");
            }
        }
    }

    private String nombreUnidad(Long empresaId, Long unidadId) {
        return unidades.findById(unidadId)
                .filter(u -> u.getEmpresa().getId().equals(empresaId))
                .map(u -> u.getNombre() + " (" + u.getCodigo() + ")")
                .orElse("con id " + unidadId);
    }

    @Override
    public Long unidadBase(Long empresaId, Long productoId) {
        var respuesta = catalogo.enviar(empresaId, "/api/v1/validaciones/productos",
                new Consulta(Set.of(productoId), Set.of()), Response.class);
        if (!respuesta.exito() || respuesta.datos() == null) throw new ClienteErp.Fallo(503);
        return respuesta.datos().stream().filter(p -> productoId.equals(p.id()) && p.unidadBaseId() != null)
                .map(Producto::unidadBaseId).findFirst().orElseThrow(() -> new ClienteErp.Fallo(503));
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
                    String sku, String nombre, String tipo) {}
}
