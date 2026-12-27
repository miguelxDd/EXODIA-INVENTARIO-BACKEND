package com.exodia.inventario.infraestructura.integracion;

import com.exodia.inventario.domain.enums.Magnitud;
import com.exodia.inventario.domain.vo.DatosUnidad;
import com.exodia.inventario.domain.vo.MedidaUnidad;
import com.exodia.sesion.servicio.Credencial;
import com.exodia.sesion.Sesion;
import com.exodia.sesion.cliente.ClienteInterno;
import com.exodia.sesion.cliente.ClientesInternos;
import com.exodia.sesion.cliente.FalloRemoto;
import com.exodia.sesion.correlacion.Correlacion;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Optional;

@Component
public class UnidadCatalogoAdapterRest implements UnidadCatalogoAdapter {

    private final ClienteInterno catalogo;

    public UnidadCatalogoAdapterRest(ClientesInternos clientes) {
        catalogo = clientes.para("catalogo");
    }

    @Override
    public Optional<DatosUnidad> buscar(Long empresaId, Long unidadId) {
        Response respuesta;
        try {
            var peticion = Sesion.deServicio()
                    ? catalogo.get("/interno/v1/unidades/{id}", unidadId).credencial(Credencial.SERVICIO)
                            .acciones("catalogo.unidad.consultar")
                    : catalogo.get("/api/v1/unidades/{id}", unidadId);
            respuesta = peticion.empresa(empresaId).ejecutar(Response.class);
        } catch (FalloRemoto fallo) {
            if (fallo.estado() == 404) return Optional.empty();
            throw fallo;
        }
        Datos d = respuesta.datos();
        if (!respuesta.exito() || d == null || !unidadId.equals(d.id()) || d.magnitud() == null
                || d.decimales() == null || d.activo() == null) throw noDisponible();
        Magnitud magnitud;
        try {
            magnitud = Magnitud.valueOf(d.magnitud());
        } catch (IllegalArgumentException desconocida) {
            throw noDisponible();
        }
        var datos = new DatosUnidad(d.codigo(), d.nombre(), d.abreviatura(),
                new MedidaUnidad(magnitud, d.factorReferencia()), d.decimales(), d.activo(),
                d.version() == null ? 0 : d.version(), d.codigoMh());
        if (!datos.valida()) throw noDisponible();
        return Optional.of(datos);
    }

    private static FalloRemoto noDisponible() {
        return new FalloRemoto(503, null, null, Correlacion.obtener());
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Response(boolean exito, Datos datos) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Datos(Long id, String codigo, String nombre, String abreviatura, String magnitud,
                 BigDecimal factorReferencia, Integer decimales, Boolean activo, Long version,
                 Integer codigoMh) {}
}
