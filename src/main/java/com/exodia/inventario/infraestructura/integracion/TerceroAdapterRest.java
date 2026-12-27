package com.exodia.inventario.infraestructura.integracion;

import com.exodia.sesion.servicio.Credencial;
import com.exodia.sesion.Sesion;
import com.exodia.sesion.cliente.ClienteInterno;
import com.exodia.sesion.cliente.ClientesInternos;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Slf4j
@Component
public class TerceroAdapterRest implements TerceroAdapter {

    private final ClienteInterno catalogo;

    public TerceroAdapterRest(ClientesInternos clientes) {
        catalogo = clientes.para("catalogo");
    }

    @Override
    public Optional<Tercero> describir(Long empresaId, Long terceroId) {
        try {
            var peticion = Sesion.deServicio()
                    ? catalogo.get("/interno/v1/terceros/{id}", terceroId).credencial(Credencial.SERVICIO)
                            .acciones("catalogo.tercero.consultar")
                    : catalogo.get("/api/v1/terceros/{id}", terceroId);
            var respuesta = peticion.empresa(empresaId)
                    .ejecutar(Response.class);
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
