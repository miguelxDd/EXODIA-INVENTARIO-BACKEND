package com.exodia.inventario.aplicacion.consulta.alcance;

import com.exodia.inventario.domain.enums.TipoAlcance;
import com.exodia.inventario.domain.enums.TipoNodo;
import com.exodia.inventario.domain.modelo.estructura.NodoEstructura;
import com.exodia.inventario.exception.EntidadNoEncontradaException;
import com.exodia.inventario.repository.estructura.NodoEstructuraRepository;
import com.exodia.inventario.repository.existencias.FiltroExistencias;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public class AlcanceNodo implements AlcanceExistencias {

    private static final String UBICACIONES_DEL_SUBARBOL = """
            IN (WITH RECURSIVE arbol AS (
                    SELECT id FROM inv_nodos_estructura WHERE id = :alcanceId
                    UNION ALL
                    SELECT n.id FROM inv_nodos_estructura n JOIN arbol a ON n.padre_id = a.id
                )
                SELECT u.id FROM inv_ubicaciones u JOIN arbol a ON u.nodo_id = a.id)
            """;

    private final TipoNodo tipoNodo;
    private final NodoEstructuraRepository nodos;
    private final HijosDeAlcance hijos;

    @Override
    public TipoAlcance tipo() {
        return TipoAlcance.valueOf(tipoNodo.name());
    }

    @Override
    public Alcance resolver(Long empresaId, Long id) {
        NodoEstructura nodo = nodos.findByIdAndEmpresaId(id, empresaId)
                .filter(n -> n.getTipo() == tipoNodo && Boolean.TRUE.equals(n.getActivo()))
                .orElseThrow(() -> new EntidadNoEncontradaException(tipoNodo.getEtiqueta(), id));
        Long bodegaId = nodo.getBodega().getId();
        return new Alcance(tipo(), id, nodo.getCodigo(), nodo.getCodigoBarras(), nodo.getNombre(), bodegaId, null,
                RutaAlcance.hasta(nodo),
                new FiltroExistencias(id, "c.ubicacion_id " + UBICACIONES_DEL_SUBARBOL,
                        "o.ubicacion_id " + UBICACIONES_DEL_SUBARBOL, null),
                saldos -> hijos.deEstructura(empresaId, bodegaId, id, saldos));
    }
}
