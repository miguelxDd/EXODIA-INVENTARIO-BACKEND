package com.exodia.inventario.aplicacion.comando;

import java.time.Instant;
import java.util.List;
import com.exodia.inventario.exception.EntidadNoEncontradaException;
import com.exodia.sesion.Sesion;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class EmpresaInventario {
    private final JdbcTemplate jdbc;

    @Transactional
    public void verificar(Sesion sesion) {
        long id = sesion.empresaId();
        String codigo = sesion.codigoEmpresa();
        String nombre = sesion.nombreEmpresa();
        if (codigo == null || codigo.isBlank() || codigo.length() > 20 || nombre == null || nombre.isBlank()) {
            throw new EntidadNoEncontradaException("Empresa", id);
        }
        if (nombre.length() > 200) nombre = nombre.substring(0, 200);
        int alta = jdbc.update("""
                INSERT INTO inv_empresas(id, codigo, nombre)
                VALUES (?, ?, ?) ON CONFLICT DO NOTHING
                """, id, codigo, nombre);
        if (!Boolean.TRUE.equals(jdbc.queryForObject("""
                SELECT EXISTS (SELECT 1 FROM inv_empresas WHERE id = ? AND codigo = ? AND activo)
                """, Boolean.class, id, codigo))) {
            throw new EntidadNoEncontradaException("Empresa", id);
        }
        if (alta == 1) {
            MotivosDeSistema.TODOS.forEach(m -> jdbc.update("""
                    INSERT INTO inv_motivos_ajuste(empresa_id, codigo, nombre) VALUES (?, ?, ?) ON CONFLICT DO NOTHING
                    """, id, m.getKey(), m.getValue()));
        }
    }

    public boolean proyectada(long id) {
        return Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS (SELECT 1 FROM inv_empresas WHERE id = ?)",
                Boolean.class, id));
    }

    @Transactional
    public void proyectar(long id, String codigo, String nombre) {
        verificar(new Sesion(0, id, Instant.MAX, codigo, nombre, null, null, null, null, null, null, null, null));
    }

    /** Una versión menor que la aplicada no cambia la fila; sin fila no hay nada que actualizar. */
    @Transactional
    public void actualizar(long id, String nombre, boolean activa, long version) {
        jdbc.update("""
                UPDATE inv_empresas SET nombre = ?, activo = ?, version_configuracion = ?, modificado_en = now()
                WHERE id = ? AND COALESCE(version_configuracion, -1) <= ?
                """, nombre.length() > 200 ? nombre.substring(0, 200) : nombre, activa, version, id, version);
    }

    public void exigirActiva(long id) {
        if (!Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS (SELECT 1 FROM inv_empresas WHERE id = ? AND activo)",
                Boolean.class, id))) {
            throw new EntidadNoEncontradaException("Empresa", id);
        }
    }
}
