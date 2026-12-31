package com.exodia.inventario.infraestructura.integracion;

import com.exodia.inventario.domain.enums.EstadoSucursal;
import com.exodia.inventario.domain.vo.Sucursal;
import com.exodia.sesion.cliente.ClienteInterno;
import com.exodia.sesion.cliente.ClientesInternos;
import com.exodia.sesion.cliente.FalloRemoto;
import com.exodia.sesion.cliente.InternalRequest;
import com.exodia.sesion.correlacion.Correlacion;
import com.exodia.sesion.servicio.Credencial;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

@Component
public class CanalEstructuraRest implements CanalEstructura {

    private static final String ACCION = "configuracion.estructura.consultar";
    private static final String NO_EXISTE = "CFG-010";

    private final ClienteInterno configuracion;

    public CanalEstructuraRest(ClientesInternos clientes) {
        configuracion = clientes.para("configuracion");
    }

    @Override
    public List<Sucursal> sucursales(long empresaId) {
        var respuesta = servicio(configuracion.get("/interno/v1/sucursales"), empresaId).ejecutar(Lista.class);
        if (!respuesta.exito() || respuesta.datos() == null) throw noDisponible();
        return respuesta.datos().stream().map(CanalEstructuraRest::convertir).toList();
    }

    @Override
    public Optional<Sucursal> sucursal(long empresaId, long sucursalId) {
        try {
            var respuesta = servicio(configuracion.get("/interno/v1/sucursales/{id}", sucursalId), empresaId)
                    .ejecutar(Una.class);
            if (!respuesta.exito() || respuesta.datos() == null
                    || !Long.valueOf(sucursalId).equals(respuesta.datos().id())) {
                throw noDisponible();
            }
            return Optional.of(convertir(respuesta.datos()));
        } catch (FalloRemoto fallo) {
            if (fallo.estado() == 404 && fallo.codigo().filter(NO_EXISTE::equals).isPresent()) return Optional.empty();
            throw fallo;
        }
    }

    private static InternalRequest servicio(InternalRequest peticion, long empresaId) {
        return peticion.credencial(Credencial.SERVICIO).acciones(ACCION).empresa(empresaId);
    }

    private static Sucursal convertir(Remota r) {
        if (r.id() == null || r.codigo() == null || r.nombre() == null || r.estado() == null
                || r.esCasaMatriz() == null || r.version() == null) {
            throw noDisponible();
        }
        return new Sucursal(r.id(), r.codigo(), r.nombre(), r.esCasaMatriz(), r.estado(), r.version());
    }

    private static FalloRemoto noDisponible() {
        return new FalloRemoto(503, null, null, Correlacion.obtener());
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Lista(boolean exito, List<Remota> datos) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Una(boolean exito, Remota datos) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Remota(Long id, String codigo, String nombre, Boolean esCasaMatriz, EstadoSucursal estado, Long version) {}
}
