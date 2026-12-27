package com.exodia.inventario.infraestructura.integracion;

import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.Optional;

@Component
@Slf4j
public class FichasProducto {
    private final JdbcTemplate jdbc;
    private final TransactionTemplate aparte;

    public FichasProducto(JdbcTemplate jdbc, PlatformTransactionManager transacciones) {
        this.jdbc = jdbc;
        this.aparte = new TransactionTemplate(transacciones);
        aparte.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    public Optional<ProductoAdapter.Ficha> buscar(Long empresaId, Long productoId) {
        return jdbc.query("SELECT sku, nombre FROM inv_fichas_producto WHERE empresa_id = ? AND producto_id = ?",
                (rs, i) -> new ProductoAdapter.Ficha(rs.getString("sku"), rs.getString("nombre")),
                empresaId, productoId).stream().findFirst();
    }

    /** En transacción aparte: se llama desde consultas de solo lectura y nunca condiciona la operación. */
    public void recordar(Long empresaId, Long productoId, String sku, String nombre) {
        String skuVisto = vacioANulo(sku);
        String nombreVisto = vacioANulo(nombre);
        if (skuVisto == null && nombreVisto == null) return;
        try {
            var actual = buscar(empresaId, productoId);
            if (actual.isPresent() && (skuVisto == null || skuVisto.equals(actual.get().sku()))
                    && (nombreVisto == null || nombreVisto.equals(actual.get().nombre()))) return;
            aparte.executeWithoutResult(estado -> jdbc.update("""
                    INSERT INTO inv_fichas_producto AS f (empresa_id, producto_id, sku, nombre) VALUES (?, ?, ?, ?)
                    ON CONFLICT (empresa_id, producto_id) DO UPDATE
                    SET sku = COALESCE(EXCLUDED.sku, f.sku), nombre = COALESCE(EXCLUDED.nombre, f.nombre)
                    """, empresaId, productoId, skuVisto, nombreVisto));
        } catch (RuntimeException e) {
            log.warn("No se pudo guardar la ficha del producto {} de la empresa {}", productoId, empresaId, e);
        }
    }

    private static String vacioANulo(String valor) {
        return valor == null || valor.isBlank() ? null : valor;
    }
}
