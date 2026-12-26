package com.exodia.inventario.aplicacion.consulta.alcance;

import com.exodia.inventario.aplicacion.consulta.LecturaQueryService;
import com.exodia.inventario.domain.enums.TipoAlcance;
import com.exodia.inventario.exception.OperacionInvalidaException;
import org.springframework.stereotype.Component;

import java.util.List;

/** Resuelve un alcance por su código leído o por tipo e id. */
@Component
public class SelectorAlcance {

    private final List<AlcanceExistencias> alcances;
    private final LecturaQueryService lecturas;

    public SelectorAlcance(List<AlcanceExistencias> alcances, LecturaQueryService lecturas) {
        this.alcances = alcances;
        this.lecturas = lecturas;
    }

    public Alcance resolver(Long empresaId, String codigo, TipoAlcance tipo, Long id) {
        if (codigo != null && !codigo.isBlank()) {
            var lectura = lecturas.resolver(empresaId, codigo);
            TipoAlcance leido = TipoAlcance.de(lectura.tipo()).orElseThrow(() -> new OperacionInvalidaException(
                    "El codigo identifica " + lectura.tipo().name().toLowerCase() + ", no un alcance de existencias"));
            return resolver(empresaId, leido, lectura.id());
        }
        if (tipo == null || id == null) {
            throw new OperacionInvalidaException("Indica un codigo leido o el tipo y el id del alcance");
        }
        return resolver(empresaId, tipo, id);
    }

    private Alcance resolver(Long empresaId, TipoAlcance tipo, Long id) {
        return alcances.stream().filter(a -> a.tipo() == tipo).findFirst()
                .orElseThrow(() -> new OperacionInvalidaException("Alcance no admitido: " + tipo))
                .resolver(empresaId, id);
    }
}
