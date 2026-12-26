package com.exodia.inventario.aplicacion.consulta.alcance;

import com.exodia.inventario.domain.enums.TipoNodo;
import com.exodia.inventario.repository.estructura.NodoEstructuraRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class AlcanceNodoFabrica {

    private final NodoEstructuraRepository nodos;
    private final HijosDeAlcance hijos;

    public AlcanceExistencias de(TipoNodo tipo) {
        return new AlcanceNodo(tipo, nodos, hijos);
    }
}
