package com.exodia.inventario.interfaz.rest.acceso;

import com.exodia.sesion.autorizacion.Autorizacion;
import lombok.RequiredArgsConstructor;
import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyAdvice;

@ControllerAdvice
@RequiredArgsConstructor
public class CostosSoloConPermisoAdvice implements ResponseBodyAdvice<Object> {
    private static final String VER_COSTOS = "inventario.costo.consultar";

    private final Autorizacion autorizacion;

    @Override
    public boolean supports(MethodParameter retorno, Class<? extends HttpMessageConverter<?>> conversor) {
        return true;
    }

    @Override
    public Object beforeBodyWrite(Object cuerpo, MethodParameter retorno, MediaType tipo,
            Class<? extends HttpMessageConverter<?>> conversor, ServerHttpRequest peticion,
            ServerHttpResponse respuesta) {
        var actual = RequestContextHolder.getRequestAttributes();
        if (actual != null && ocultar(retorno, peticion.getURI().getPath())) {
            actual.setAttribute(OmisionDeCostos.ATRIBUTO, true, RequestAttributes.SCOPE_REQUEST);
        }
        return cuerpo;
    }

    private boolean ocultar(MethodParameter retorno, String ruta) {
        if (ruta.startsWith("/api/")) return !autorizacion.tiene(VER_COSTOS);
        var fuente = retorno == null ? null : retorno.getMethodAnnotation(FuenteInterna.class);
        // El token delegado solo trae las acciones que pidió el consumidor, no las del usuario.
        return fuente != null && !fuente.valorizada() && !autorizacion.tiene(VER_COSTOS);
    }
}
