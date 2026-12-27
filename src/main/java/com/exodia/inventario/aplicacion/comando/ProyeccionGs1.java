package com.exodia.inventario.aplicacion.comando;

import com.exodia.inventario.infraestructura.integracion.EmpresaGs1Adapter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Copia local del prefijo GS1 que Configuración guarda de cada empresa; si no responde, se conserva la anterior. */
@Slf4j
@Component
public class ProyeccionGs1 {

    private final EmpresaGs1Adapter configuracion;
    private final JdbcTemplate jdbc;
    private final long vigencia;
    private final Map<Long, Long> consultadas = new ConcurrentHashMap<>();

    public ProyeccionGs1(EmpresaGs1Adapter configuracion, JdbcTemplate jdbc,
                         @Value("${inventario.gs1.vigencia:60s}") Duration vigencia) {
        this.configuracion = configuracion;
        this.jdbc = jdbc;
        this.vigencia = vigencia.toNanos();
    }

    public void sincronizar(Long empresaId) {
        long ahora = System.nanoTime();
        Long anterior = consultadas.get(empresaId);
        if (anterior != null && ahora - anterior < vigencia) {
            return;
        }
        consultadas.put(empresaId, ahora);
        try {
            configuracion.consultar(empresaId).ifPresent(gs1 -> jdbc.update("""
                    UPDATE inv_empresas SET prefijo_gs1 = ?, digito_extension_sscc = ?
                    WHERE id = ? AND (prefijo_gs1 IS DISTINCT FROM ? OR digito_extension_sscc <> ?)
                    """, gs1.prefijo(), gs1.digitoExtension(), empresaId, gs1.prefijo(), gs1.digitoExtension()));
        } catch (RuntimeException e) {
            log.warn("No se pudo actualizar el prefijo GS1 de la empresa {}: {}", empresaId, e.toString());
        }
    }
}
