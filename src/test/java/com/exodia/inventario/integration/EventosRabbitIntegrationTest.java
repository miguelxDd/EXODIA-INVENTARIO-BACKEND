package com.exodia.inventario.integration;

import com.exodia.mensajeria.EventoIntegracion;
import com.exodia.mensajeria.PublicadorEventos;
import java.util.Map;
import com.exodia.inventario.infraestructura.integracion.EventosNotificaciones;
import com.exodia.inventario.infraestructura.programacion.AlertaVencimientoJob;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.TestPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.rabbitmq.RabbitMQContainer;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@Tag("integration")
@Testcontainers
@DirtiesContext
@TestPropertySource(properties = "exodia.mensajeria.enabled=true")
class EventosRabbitIntegrationTest extends EventosNotificacionesBase {

    @Container
    @ServiceConnection
    static RabbitMQContainer rabbitmq = new RabbitMQContainer("rabbitmq:4-management-alpine");

    @Autowired private EventosNotificaciones eventos;
    @Autowired private RabbitTemplate rabbit;
    @Autowired private RabbitAdmin admin;
    @Autowired private AlertaVencimientoJob tarea;
    @Autowired private PublicadorEventos publicador;

    @Test
    void conMensajeriaLaTareaAnotaLosLotesPorVencer() {
        var e = escenario();
        contenedor(e, 7201, lote(e, 7201, "L-9", LocalDate.now().plusDays(50)), "4");

        tarea.verificarVencimientos();

        assertEquals("L-9", eventos(e, "inventario.lote.por-vencer").getFirst().at("/datos/lote").asText());
    }

    @Test
    void unEventoDeSucursalRefrescaLaProyeccion() throws InterruptedException {
        long empresa = escenario().empresa().getId();
        publicador.publicar(EventoIntegracion.nuevo("configuracion.sucursal.creada", empresa, "configuracion",
                Map.of("sucursalId", 2, "codigo", "002", "nombre", "Sucursal 02", "esCasaMatriz", false,
                        "activa", true)));

        String consulta = "SELECT COUNT(*) FROM inv_sucursales WHERE empresa_id = ? AND id = 2";
        for (int i = 0; i < 100 && jdbc.queryForObject(consulta, Long.class, empresa) == 0; i++) Thread.sleep(100);

        assertEquals(1L, jdbc.queryForObject(consulta, Long.class, empresa));
    }

    @Test
    void elRelevoEntregaEnRabbitLoAnotadoEnLaTransaccion() {
        var cola = new Queue("prueba.inventario", false, true, false);
        admin.declareQueue(cola);
        admin.declareBinding(BindingBuilder.bind(cola).to(new TopicExchange("exodia.eventos")).with("inventario.#"));
        var e = escenario();

        assertThrows(IllegalStateException.class,
                () -> eventos.diferenciaConciliacion(e.empresa().getId(), 1, List.of()));
        en(() -> eventos.diferenciaConciliacion(e.empresa().getId(), 3, List.of()));

        // El relevo entrega también lo que dejaron otras pruebas en la misma base.
        String empresa = "\"empresaId\":" + e.empresa().getId() + ",";
        String recibido;
        do {
            var mensaje = rabbit.receive(cola.getName(), 20_000);
            assertNotNull(mensaje);
            recibido = new String(mensaje.getBody(), StandardCharsets.UTF_8);
        } while (!recibido.contains(empresa));
        assertTrue(recibido.contains("\"totalDiferencias\":3"));
    }
}
