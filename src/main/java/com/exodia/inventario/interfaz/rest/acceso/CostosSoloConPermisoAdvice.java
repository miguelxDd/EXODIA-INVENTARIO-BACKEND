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
        // /interno no tiene usuario al que preguntar y su contrato es con otro servicio.
        if (actual != null && peticion.getURI().getPath().startsWith("/api/") && !autorizacion.tiene(VER_COSTOS)) {
            actual.setAttribute(OmisionDeCostos.ATRIBUTO, true, RequestAttributes.SCOPE_REQUEST);
        }
        return cuerpo;
    }
}
