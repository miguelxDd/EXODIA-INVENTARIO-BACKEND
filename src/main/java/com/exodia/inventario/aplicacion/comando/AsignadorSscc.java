package com.exodia.inventario.aplicacion.comando;

import com.exodia.codigos.exception.CodigoInvalidoException;
import com.exodia.codigos.gs1.Sscc;
import com.exodia.inventario.domain.modelo.contenedor.Contenedor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Da un SSCC a cada contenedor nuevo de una empresa con prefijo GS1. */
@Slf4j
@Component
@RequiredArgsConstructor
public class AsignadorSscc {

    private final JdbcTemplate jdbc;

    @Transactional(propagation = Propagation.MANDATORY)
    public void asignar(Contenedor contenedor) {
        Long empresaId = contenedor.getEmpresa().getId();
        var prefijos = jdbc.query("""
                SELECT prefijo_gs1, digito_extension_sscc FROM inv_empresas WHERE id = ? AND prefijo_gs1 IS NOT NULL
                """, (rs, i) -> new Prefijo(rs.getString(1), rs.getInt(2)), empresaId);
        if (prefijos.isEmpty()) {
            return;
        }
        Long serie = jdbc.queryForObject("""
                INSERT INTO inv_secuencias_sscc AS s (empresa_id, siguiente) VALUES (?, 2)
                ON CONFLICT (empresa_id) DO UPDATE SET siguiente = s.siguiente + 1
                RETURNING siguiente - 1
                """, Long.class, empresaId);
        var prefijo = prefijos.getFirst();
        try {
            contenedor.setSscc(Sscc.generar(prefijo.extension(), prefijo.valor(), serie));
        } catch (CodigoInvalidoException e) {
            // Una etiqueta logística no justifica rechazar la mercadería.
            log.error("Empresa {} sin SSCC para el contenedor {}: {}", empresaId, contenedor.getCodigoBarras(), e.getMessage());
        }
    }

    private record Prefijo(String valor, int extension) {
    }
}
