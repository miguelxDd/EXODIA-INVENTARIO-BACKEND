package com.exodia.inventario.infraestructura.integracion;

import com.exodia.inventario.domain.modelo.integracion.EventoOutbox;
import com.exodia.sesion.correlacion.Correlacion;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "inventario.outbox.enabled", havingValue = "true")
public class OutboxRelayHttp implements OutboxRelay {
    private final URI destino;
    private final String token;
    private final ObjectMapper mapper;
    private final HttpClient cliente = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();

    public OutboxRelayHttp(@Value("${inventario.outbox.url}") URI destino,
                           @Value("${inventario.outbox.token}") String token,
                           ObjectMapper mapper, Environment entorno) {
        boolean local = entorno.matchesProfiles("!prod & (dev | test)") && "http".equals(destino.getScheme());
        if (destino.getHost() == null || destino.getUserInfo() != null || destino.getFragment() != null
                || (!local && !"https".equals(destino.getScheme())) || !token.matches("[A-Za-z0-9_-]{43,128}")) {
            throw new IllegalArgumentException("Configuración de entrega inválida");
        }
        this.destino = destino;
        this.token = token;
        this.mapper = mapper;
    }

    @Override
    public String publicar(EventoOutbox evento) {
        String clave = evento.referenciaEntrega();
        try {
            var sobre = mapper.createObjectNode();
            sobre.put("eventoId", clave);
            sobre.put("empresaId", evento.getEmpresa().getId());
            sobre.put("tipo", evento.getEventType());
            sobre.put("agregado", evento.getAggregateType());
            sobre.put("agregadoId", evento.getAggregateId());
            sobre.put("correlacion", evento.getCorrelationId());
            sobre.set("datos", mapper.readTree(evento.getPayloadJson()));
            var constructor = HttpRequest.newBuilder(destino).timeout(Duration.ofSeconds(3))
                    .header("Authorization", "Bearer " + token)
                    .header("Content-Type", "application/json")
                    .header("Idempotency-Key", clave)
                    .POST(HttpRequest.BodyPublishers.ofByteArray(mapper.writeValueAsBytes(sobre)));
            if (Correlacion.valida(evento.getCorrelationId())) {
                constructor.header(Correlacion.CABECERA, evento.getCorrelationId());
            }
            var solicitud = constructor.build();
            var respuesta = cliente.send(solicitud, HttpResponse.BodyHandlers.discarding());
            if ((respuesta.statusCode() != 200 && respuesta.statusCode() != 201 && respuesta.statusCode() != 204)
                    || !respuesta.headers().allValues("X-Evento-Confirmado").equals(java.util.List.of(clave))) {
                throw new IllegalStateException("Entrega sin acuse válido");
            }
            return respuesta.headers().firstValue("X-Evento-Confirmado").orElseThrow();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Entrega interrumpida");
        } catch (IOException ex) {
            throw new IllegalStateException("Fallo de entrega");
        }
    }
}
