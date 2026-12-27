package com.exodia.inventario.infraestructura.integracion;

import com.exodia.inventario.domain.enums.Magnitud;
import com.exodia.inventario.domain.vo.DatosUnidad;
import com.exodia.inventario.domain.vo.MedidaUnidad;
import com.exodia.sesion.ClienteErp;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Optional;

@Component
public class UnidadCatalogoAdapterRest implements UnidadCatalogoAdapter {

    private final ClienteErp catalogo;

    public UnidadCatalogoAdapterRest(Environment entorno) {
        catalogo = new ClienteErp(entorno, "CATALOGO_BASE_URL", 8084);
    }

    @Override
    public Optional<DatosUnidad> buscar(Long empresaId, Long unidadId) {
        Response respuesta;
        try {
            respuesta = catalogo.consultar(empresaId, "/api/v1/unidades/" + unidadId, Response.class);
        } catch (ClienteErp.Fallo fallo) {
            if (fallo.estado() == 404) return Optional.empty();
            throw fallo;
        }
        Datos d = respuesta.datos();
        if (!respuesta.exito() || d == null || !unidadId.equals(d.id()) || d.magnitud() == null
                || d.decimales() == null || d.activo() == null) throw new ClienteErp.Fallo(503);
        Magnitud magnitud;
        try {
            magnitud = Magnitud.valueOf(d.magnitud());
        } catch (IllegalArgumentException desconocida) {
            throw new ClienteErp.Fallo(503);
        }
        var datos = new DatosUnidad(d.codigo(), d.nombre(), d.abreviatura(),
                new MedidaUnidad(magnitud, d.factorReferencia()), d.decimales(), d.activo(),
                d.version() == null ? 0 : d.version(), d.codigoMh());
        if (!datos.valida()) throw new ClienteErp.Fallo(503);
        return Optional.of(datos);
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Response(boolean exito, Datos datos) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Datos(Long id, String codigo, String nombre, String abreviatura, String magnitud,
                 BigDecimal factorReferencia, Integer decimales, Boolean activo, Long version,
                 Integer codigoMh) {}
}
