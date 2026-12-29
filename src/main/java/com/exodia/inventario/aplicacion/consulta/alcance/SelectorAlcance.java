package com.exodia.inventario.aplicacion.consulta.alcance;

import com.exodia.inventario.domain.enums.RecursoBodega;
import com.exodia.inventario.aplicacion.acceso.AlcanceBodegas;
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

    private final AlcanceBodegas alcanceBodegas;

    public SelectorAlcance(List<AlcanceExistencias> alcances, LecturaQueryService lecturas,
                           AlcanceBodegas alcanceBodegas) {
        this.alcanceBodegas = alcanceBodegas;
        this.alcances = alcances;
        this.lecturas = lecturas;
    }

    public Alcance resolver(Long empresaId, String codigo, TipoAlcance tipo, Long id) {
        if (codigo != null && !codigo.isBlank()) {
            var lectura = lecturas.resolver(empresaId, codigo);
            TipoAlcance leido = TipoAlcance.de(lectura.tipo()).orElseThrow(() -> new OperacionInvalidaException(
                    "El código identifica " + lectura.tipo().name().toLowerCase() + ", no un alcance de existencias"));
            return resolver(empresaId, leido, lectura.id());
        }
        if (tipo == null || id == null) {
            throw new OperacionInvalidaException("Indica un código leído o el tipo y el id del alcance");
        }
        return resolver(empresaId, tipo, id);
    }

    private Alcance resolver(Long empresaId, TipoAlcance tipo, Long id) {
        var resuelto = alcances.stream().filter(a -> a.tipo() == tipo).findFirst()
                .orElseThrow(() -> new OperacionInvalidaException("Alcance no admitido: " + tipo))
                .resolver(empresaId, id);
        if (resuelto.bodegaId() != null) alcanceBodegas.exigirBodega(empresaId, resuelto.bodegaId());
        if (tipo == TipoAlcance.LOTE) alcanceBodegas.exigir(empresaId, RecursoBodega.LOTE, id);
        return resuelto.conFiltro(resuelto.filtro().acotado(alcanceBodegas.visibles(empresaId)));
    }
}
