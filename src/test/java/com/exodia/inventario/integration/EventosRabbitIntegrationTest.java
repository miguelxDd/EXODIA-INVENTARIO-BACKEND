package com.exodia.inventario.integration;

import com.exodia.inventario.infraestructura.integracion.EventosNotificaciones;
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
