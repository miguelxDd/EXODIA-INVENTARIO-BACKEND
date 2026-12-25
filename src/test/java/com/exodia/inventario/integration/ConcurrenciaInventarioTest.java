package com.exodia.inventario.integration;

import com.exodia.inventario.aplicacion.comando.ComandoUnico;
import com.exodia.inventario.repository.integracion.EventoOutboxRepository;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import static org.junit.jupiter.api.Assertions.*;

class ConcurrenciaInventarioTest extends BaseIntegrationTest {
    @Autowired JdbcTemplate jdbc;
    @Autowired TransactionTemplate tx;
    @Autowired ComandoUnico comandos;
    @Autowired EventoOutboxRepository eventos;
    @Autowired com.exodia.inventario.aplicacion.consulta.SalidaVentaQueryService salidas;

    private long empresa() {
        return jdbc.queryForObject("INSERT INTO inv_empresas (codigo, nombre) VALUES (?, 'Prueba') RETURNING id",
                Long.class, UUID.randomUUID().toString().substring(0, 16));
    }

    @Test
    void dosSolicitudesSimultaneasEjecutanUnSoloComando() throws Exception {
        long id = empresa();
        var veces = new AtomicInteger();
        var inicio = new CountDownLatch(1);
        try (var hilos = Executors.newVirtualThreadPerTaskExecutor()) {
            var tareas = java.util.stream.IntStream.range(0, 2).mapToObj(i -> hilos.submit(() -> {
                inicio.await();
                return comandos.ejecutar(id, "RECEPCION", "r1", List.of(10), Integer.class, veces::incrementAndGet);
            })).toList();
            inicio.countDown();
            for (var tarea : tareas) assertEquals(1, tarea.get(15, TimeUnit.SECONDS).intValue());
            assertEquals(1, veces.get());
            assertThrows(ComandoUnico.Conflicto.class, () ->
                    comandos.ejecutar(id, "RECEPCION", "r1", List.of(11), Integer.class, veces::incrementAndGet));
            assertEquals(2, comandos.ejecutar(empresa(), "RECEPCION", "r1", List.of(10),
                    Integer.class, veces::incrementAndGet).intValue());
        }
    }

    @Test
    void dosPublicadoresNoReservanElMismoEvento() {
        long id = empresa();
        jdbc.update("""
                INSERT INTO inv_eventos_outbox (empresa_id,aggregate_type,aggregate_id,event_type,payload_json)
                VALUES (?, 'Recepcion', 1, 'recibido', '{}')
                """, id);
        var segunda = new TransactionTemplate(tx.getTransactionManager());
        segunda.setPropagationBehavior(TransactionTemplate.PROPAGATION_REQUIRES_NEW);
        tx.executeWithoutResult(t -> {
            var primero = eventos.reservarLote(5);
            assertFalse(primero.isEmpty());
            segunda.executeWithoutResult(t2 -> {
                var otros = eventos.reservarLote(5);
                assertTrue(otros.stream().noneMatch(e -> primero.stream().anyMatch(p -> p.getId().equals(e.getId()))));
            });
        });
    }

    @Test
    void unaVentaConPickingCompletadoNoAdmiteOtroDescuento() {
        long id = empresa();
        var bodega = jdbc.queryForObject("""
                INSERT INTO inv_bodegas(empresa_id,codigo,nombre) VALUES (?, 'B', 'Principal') RETURNING id
                """, Long.class, id);
        jdbc.update("""
                INSERT INTO inv_ordenes_picking(empresa_id,numero_orden,bodega_id,tipo_picking,tipo_referencia,referencia_id,estado)
                VALUES (?, 'P1', ?, 'ORDEN_VENTA', 'VENTA', 91, 'COMPLETADO')
                """, id, bodega);
        jdbc.update("""
                INSERT INTO inv_unidades(empresa_id, codigo, nombre, abreviatura) VALUES (?, 'UN', 'Unidad', 'U')
                """, id);
        jdbc.update("""
                INSERT INTO inv_picking_lineas(orden_picking_id, producto_id, unidad_id, cantidad_solicitada, cantidad_pickeada)
                SELECT p.id, 10, u.id, 2, 2 FROM inv_ordenes_picking p
                JOIN inv_unidades u ON u.empresa_id = p.empresa_id WHERE p.empresa_id = ?
                """, id);
        var salida = salidas.consultar(id, 91);
        assertEquals(2, salida.lineas().getFirst().cantidad().intValueExact());
        assertThrows(com.exodia.inventario.exception.EntidadNoEncontradaException.class,
                () -> salidas.consultar(empresa(), 91));
        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update("""
                INSERT INTO inv_ajustes(empresa_id, numero_ajuste, bodega_id, tipo_ajuste_id, tipo_referencia, referencia_id)
                VALUES (?, 'V1', ?, (SELECT id FROM inv_tipos_ajuste WHERE codigo='VENTA_FACTURADA'), 'VENTA', 91)
                """, id, bodega));
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM inv_salidas_venta WHERE empresa_id = ?",
                Integer.class, id).intValue());
    }
}
