package com.exodia.inventario.infraestructura.integracion;

import com.exodia.sesion.servicio.Credencial;
import com.exodia.sesion.servicio.TokensServicio;
import com.exodia.sesion.cliente.ClientesInternos;
import com.exodia.sesion.cliente.ClienteInterno;
import com.exodia.sesion.cliente.FalloRemoto;
import com.exodia.sesion.correlacion.Correlacion;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class EmpresaGs1AdapterRest implements EmpresaGs1Adapter {

    private static final String ACCION = "configuracion.empresa_estado.consultar";

    private final ClienteInterno configuracion;

    private final TokensServicio tokens;

    public EmpresaGs1AdapterRest(ClientesInternos clientes, TokensServicio tokens) {
        configuracion = clientes.para("configuracion");
        this.tokens = tokens;
    }

    @Override
    public Optional<Gs1> consultar(long empresaId) {
        Response empresa = leer(empresaId);
        if (empresa == null) {
            return Optional.empty();
        }
        String prefijo = empresa.prefijoGs1() != null && empresa.prefijoGs1().matches("\\d{7,11}")
                ? empresa.prefijoGs1() : null;
        Integer extension = empresa.digitoExtensionSscc();
        return Optional.of(new Gs1(prefijo, extension != null && extension >= 0 && extension <= 9 ? extension : 0));
    }

    @Override
    public Optional<Identidad> identidad(long empresaId) {
        try {
            Response empresa = leer(empresaId);
            return empresa == null || !Boolean.TRUE.equals(empresa.activa()) || empresa.codigo() == null
                    || empresa.nombre() == null ? Optional.empty()
                    : Optional.of(new Identidad(empresa.codigo(), empresa.nombre()));
        } catch (FalloRemoto e) {
            if (e.estado() == 404) return Optional.empty();
            throw new FalloRemoto(503, null, null, Correlacion.obtener());
        }
    }

    private Response leer(long empresaId) {
        if (!tokens.configurado()) return null;
        Response empresa = configuracion.get("/interno/v1/empresas/{id}", empresaId)
                .credencial(Credencial.SERVICIO_SIN_USUARIO).acciones(ACCION).empresa(empresaId)
                .ejecutar(Response.class);
        return empresa == null || empresa.id() == null || empresa.id() != empresaId ? null : empresa;
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Response(Long id, String codigo, String nombre, Boolean activa, String prefijoGs1,
                    Integer digitoExtensionSscc) {
    }
}
