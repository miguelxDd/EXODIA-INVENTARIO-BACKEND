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
                if (resultado == null) throw new Conflicto();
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

    public <T> T ejecutarSiHayClave(long empresa, String operacion, String clave, Object datos,
                                    Class<T> tipo, Supplier<T> accion) {
        if (clave == null) return accion.get();
        return ejecutar(empresa, operacion, clave, datos, tipo, accion);
    }

    public static final class Conflicto extends RuntimeException {}
    public static final class ClaveInvalida extends RuntimeException {}
}
