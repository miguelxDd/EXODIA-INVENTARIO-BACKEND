package com.exodia.inventario.aplicacion.consulta;

import com.exodia.inventario.domain.enums.TipoAlcance;
import com.exodia.inventario.interfaz.dto.response.ExistenciasAlcanceResponse;

public interface ExistenciasAlcanceQueryService {

    ExistenciasAlcanceResponse consultar(Long empresaId, String codigo, TipoAlcance tipo, Long id, Pagina contenedores,
                                         Pagina productos);

    record Pagina(int numero, int tamanio) {
        public long salto() {
            return (long) numero * tamanio;
        }
    }
}
