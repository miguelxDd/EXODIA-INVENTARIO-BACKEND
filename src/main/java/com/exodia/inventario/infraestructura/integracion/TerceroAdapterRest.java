package com.exodia.inventario.infraestructura.integracion;

import com.exodia.sesion.ClienteErp;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Slf4j
@Component
public class TerceroAdapterRest implements TerceroAdapter {

    private final ClienteErp catalogo;

    public TerceroAdapterRest(Environment entorno) {
        catalogo = new ClienteErp(entorno, "CATALOGO_BASE_URL", 8084);
    }

    @Override
    public Optional<Tercero> describir(Long empresaId, Long terceroId) {
        try {
            var respuesta = catalogo.consultar(empresaId, "/api/v1/terceros/" + terceroId, Response.class);
            return Optional.ofNullable(respuesta.datos())
                    .map(t -> new Tercero(t.nombre(), t.codigoPais()));
        } catch (RuntimeException e) {
            log.warn("No se pudo copiar el tercero {}: {}", terceroId, e.getMessage());
            return Optional.empty();
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Response(boolean exito, Datos datos) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Datos(String nombre, String codigoPais) {}
}
