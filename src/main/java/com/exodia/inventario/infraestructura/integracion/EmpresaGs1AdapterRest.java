package com.exodia.inventario.infraestructura.integracion;

import com.exodia.sesion.correlacion.Correlacion;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Optional;

@Component
public class EmpresaGs1AdapterRest implements EmpresaGs1Adapter {

    private final RestClient cliente;
    private final String token;

    public EmpresaGs1AdapterRest(@Value("${CONFIGURACION_URL:http://localhost:8082}") URI base,
                                 @Value("${EMPRESAS_TOKEN:}") String token) {
        var fabrica = new JdkClientHttpRequestFactory(HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(1)).followRedirects(HttpClient.Redirect.NEVER).build());
        fabrica.setReadTimeout(Duration.ofSeconds(2));
        this.cliente = RestClient.builder().requestFactory(fabrica).baseUrl(base.toString()).build();
        this.token = token;
    }

    @Override
    public Optional<Gs1> consultar(long empresaId) {
        if (token.isBlank()) {
            return Optional.empty();
        }
        Response empresa = cliente.get().uri("/interno/v1/empresas/{id}", empresaId)
                .header("X-Empresas-Token", token)
                .headers(h -> Correlacion.actual().ifPresent(c -> h.set(Correlacion.CABECERA, c)))
                .retrieve().body(Response.class);
        if (empresa == null || empresa.id() == null || empresa.id() != empresaId) {
            return Optional.empty();
        }
        String prefijo = empresa.prefijoGs1() != null && empresa.prefijoGs1().matches("\\d{7,11}")
                ? empresa.prefijoGs1() : null;
        Integer extension = empresa.digitoExtensionSscc();
        return Optional.of(new Gs1(prefijo, extension != null && extension >= 0 && extension <= 9 ? extension : 0));
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Response(Long id, String prefijoGs1, Integer digitoExtensionSscc) {
    }
}
