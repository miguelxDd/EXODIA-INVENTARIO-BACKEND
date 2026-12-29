package com.exodia.inventario.aplicacion.comando;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.function.Supplier;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ComandoUnico {
    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;

    @Transactional
    public <T> T ejecutar(long empresa, String operacion, String clave, Object datos,
                          Class<T> tipo, Supplier<T> accion) {
        if (clave == null || !clave.matches("[A-Za-z0-9._:-]{1,128}")) throw new ClaveInvalida();
        try {
            String huella = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(mapper.writeValueAsBytes(datos)));
            int nuevos = jdbc.update("""
                    INSERT INTO inv_comandos (empresa_id, operacion, referencia, huella)
                    VALUES (?, ?, ?, ?) ON CONFLICT DO NOTHING
                    """, empresa, operacion, clave, huella);
            if (nuevos == 0) {
                String resultado = jdbc.queryForObject("""
                        SELECT CASE WHEN huella = ? THEN resultado END FROM inv_comandos
                        WHERE empresa_id = ? AND operacion = ? AND referencia = ?
                        """, String.class, huella, empresa, operacion, clave);
                if (resultado == null) throw descartado(empresa, operacion, clave) ? new Descartado() : new Conflicto();
                return mapper.readValue(resultado, tipo);
            }
            T resultado = java.util.Objects.requireNonNull(accion.get());
            jdbc.update("""
                    UPDATE inv_comandos SET resultado = ?
                    WHERE empresa_id = ? AND operacion = ? AND referencia = ?
                    """, mapper.writeValueAsString(resultado), empresa, operacion, clave);
            return resultado;
        } catch (JsonProcessingException | NoSuchAlgorithmException e) {
            throw new IllegalStateException("No se pudo procesar el comando", e);
        }
    }

    /**
     * Cierra una clave que no llegó a confirmarse: desde aquí no se puede ejecutar. Si el comando está en
     * curso, la inserción espera a que termine. Devuelve {@code false} si ya se había ejecutado.
     */
    @Transactional
    public boolean descartar(long empresa, String operacion, String clave) {
        int nuevos = jdbc.update("""
                INSERT INTO inv_comandos (empresa_id, operacion, referencia, huella)
                VALUES (?, ?, ?, ?) ON CONFLICT DO NOTHING
                """, empresa, operacion, clave, DESCARTE);
        return nuevos == 1 || descartado(empresa, operacion, clave);
    }

    private boolean descartado(long empresa, String operacion, String clave) {
        return DESCARTE.equals(jdbc.queryForObject("""
                SELECT huella FROM inv_comandos WHERE empresa_id = ? AND operacion = ? AND referencia = ?
                """, String.class, empresa, operacion, clave));
    }

    public <T> T ejecutarSiHayClave(long empresa, String operacion, String clave, Object datos,
                                    Class<T> tipo, Supplier<T> accion) {
        if (clave == null) return accion.get();
        return ejecutar(empresa, operacion, clave, datos, tipo, accion);
    }

    // Ninguna huella SHA-256 real es todo ceros.
    private static final String DESCARTE = "0".repeat(64);

    public static class Conflicto extends RuntimeException {}
    public static final class Descartado extends Conflicto {}
    public static final class ClaveInvalida extends RuntimeException {}
}
