package com.exodia.inventario.infraestructura.integracion;

import com.exodia.inventario.repository.catalogo.UnidadRepository;

import com.exodia.inventario.exception.OperacionInvalidaException;
import com.exodia.sesion.servicio.Credencial;
import com.exodia.sesion.Sesion;
import com.exodia.sesion.cliente.ClienteInterno;
import com.exodia.sesion.cliente.ClientesInternos;
import com.exodia.sesion.cliente.FalloRemoto;
import com.exodia.sesion.correlacion.Correlacion;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Component
public class ProductoAdapterRest implements ProductoAdapter {
    private final ClienteInterno catalogo;

    private final UnidadRepository unidades;

    private final FichasProducto fichas;

    public ProductoAdapterRest(ClientesInternos clientes, UnidadRepository unidades, FichasProducto fichas) {
        this.unidades = unidades;
        this.fichas = fichas;
        catalogo = clientes.para("catalogo");
    }

    @Override
    public void verificar(Long empresaId, List<Referencia> lineas, Set<Long> proveedores) {
        var ids = lineas.stream().map(Referencia::productoId).collect(Collectors.toSet());
        var respuesta = validar(empresaId, new Consulta(ids, proveedores));
        if (!respuesta.exito() || respuesta.datos() == null) throw noDisponible();
        var productos = new HashMap<Long, Producto>();
        for (Producto p : respuesta.datos()) {
            if (p == null || p.unidadBaseId() == null || p.manejaLote() == null || p.manejaVencimiento() == null
                    || productos.put(p.id(), p) != null) throw noDisponible();
        }
        if (!productos.keySet().equals(ids)) throw noDisponible();
        productos.values().forEach(p -> fichas.recordar(empresaId, p.id(), p.sku(), p.nombre()));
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

    private Response validar(Long empresaId, Consulta consulta) {
        var peticion = Sesion.deServicio()
                ? catalogo.post("/interno/v1/validaciones/productos").credencial(Credencial.SERVICIO)
                        .acciones("catalogo.producto.validar")
                : catalogo.post("/api/v1/validaciones/productos");
        return peticion.empresa(empresaId).cuerpo(consulta).ejecutar(Response.class);
    }

    private static FalloRemoto noDisponible() {
        return new FalloRemoto(503, null, null, Correlacion.obtener());
    }

    private String nombreUnidad(Long empresaId, Long unidadId) {
        return unidades.findById(unidadId)
                .filter(u -> u.getEmpresa().getId().equals(empresaId))
                .map(u -> u.getNombre() + " (" + u.getCodigo() + ")")
                .orElse("con id " + unidadId);
    }

    @Override
    public Long unidadBase(Long empresaId, Long productoId) {
        var respuesta = validar(empresaId, new Consulta(Set.of(productoId), Set.of()));
        if (!respuesta.exito() || respuesta.datos() == null) throw noDisponible();
        return respuesta.datos().stream().filter(p -> productoId.equals(p.id()) && p.unidadBaseId() != null)
                .map(Producto::unidadBaseId).findFirst().orElseThrow(ProductoAdapterRest::noDisponible);
    }

    @Override
    public Map<Long, Ficha> describir(Long empresaId, Set<Long> productoIds) {
        try {
            var respuesta = validar(empresaId, new Consulta(productoIds, Set.of()));
            if (!respuesta.exito() || respuesta.datos() == null) return Map.of();
            respuesta.datos().forEach(p -> fichas.recordar(empresaId, p.id(), p.sku(), p.nombre()));
            return respuesta.datos().stream().filter(p -> p.sku() != null && p.nombre() != null)
                    .collect(Collectors.toMap(Producto::id, p -> new Ficha(p.sku(), p.nombre())));
        } catch (RuntimeException e) {
            return Map.of();
        }
    }

    @Override
    public Optional<String> gtin(Long empresaId, Long productoId) {
        return ficha(empresaId, "/api/v1/productos/{id}", productoId).map(ProductoCatalogo::gtin14);
    }

    @Override
    public Optional<Identificado> porCodigo(Long empresaId, String codigo) {
        return ficha(empresaId, "/api/v1/productos/por-codigo/{codigo}", codigo)
                .map(p -> new Identificado(p.id(), p.sku(), p.nombre(), p.presentacionId() != null ? p.presentacionId()
                        : p.presentacion() == null ? null : p.presentacion().id()));
    }

    private Optional<ProductoCatalogo> ficha(Long empresaId, String ruta, Object variable) {
        try {
            var respuesta = catalogo.get(ruta, variable).empresa(empresaId).ejecutar(RespuestaProducto.class);
            if (!respuesta.exito() || respuesta.datos() == null || respuesta.datos().id() == null) throw noDisponible();
            return Optional.of(respuesta.datos());
        } catch (FalloRemoto e) {
            if (e.estado() == 404) return Optional.empty();
            throw e;
        }
    }

    record Consulta(Set<Long> productos, Set<Long> proveedores) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record RespuestaProducto(boolean exito, ProductoCatalogo datos) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record ProductoCatalogo(Long id, String sku, String nombre, String gtin14, Long presentacionId,
                            Presentacion presentacion) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Presentacion(Long id) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Response(boolean exito, List<Producto> datos) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Producto(Long id, Long unidadBaseId, Boolean manejaLote, Boolean manejaVencimiento,
                    String sku, String nombre, String tipo) {}
}
