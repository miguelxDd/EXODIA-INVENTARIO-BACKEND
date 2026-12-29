package com.exodia.inventario.interfaz.rest.acceso;

import com.exodia.inventario.aplicacion.acceso.AlcanceBodegas;
import com.exodia.inventario.aplicacion.acceso.EnAlcance;
import com.exodia.inventario.aplicacion.acceso.ExigeTodaLaEmpresa;
import com.exodia.inventario.domain.enums.RecursoBodega;
import com.exodia.sesion.Sesion;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.core.MethodParameter;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/** Comprueba lo que viene en la ruta y en los parámetros; el cuerpo lo revisa {@link CuerpoEnAlcanceAdvice}. */
@RequiredArgsConstructor
public class InterceptorAlcanceBodegas implements HandlerInterceptor {

    private final AlcanceBodegas alcance;

    @Override
    public boolean preHandle(HttpServletRequest peticion, HttpServletResponse respuesta, Object handler) {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (!(handler instanceof HandlerMethod metodo) || auth == null
                || !(auth.getPrincipal() instanceof Sesion sesion)) {
            return true;
        }
        if (metodo.hasMethodAnnotation(ExigeTodaLaEmpresa.class)
                || metodo.getBeanType().isAnnotationPresent(ExigeTodaLaEmpresa.class)) {
            alcance.exigirTodaLaEmpresa();
        }
        for (MethodParameter parametro : metodo.getMethodParameters()) {
            var marca = parametro.getParameterAnnotation(EnAlcance.class);
            if (marca != null) {
                exigir(sesion.empresaId(), marca.value(), valores(peticion, parametro));
            } else if (parametro.getParameterType().isRecord()
                    && !parametro.hasParameterAnnotation(RequestBody.class)) {
                for (var componente : parametro.getParameterType().getRecordComponents()) {
                    var suya = componente.getAnnotation(EnAlcance.class);
                    if (suya != null) {
                        exigir(sesion.empresaId(), suya.value(), parametros(peticion, componente.getName()));
                    }
                }
            }
        }
        return true;
    }

    private void exigir(long empresaId, RecursoBodega recurso, List<String> valores) {
        if (recurso == RecursoBodega.CONTENEDOR_CODIGO) {
            alcance.exigirTodos(empresaId, recurso, valores);
            return;
        }
        // Lo que no sea un número lo rechaza después el enlace del parámetro.
        alcance.exigirTodos(empresaId, recurso, valores.stream()
                .filter(v -> v.matches("\\d{1,18}")).map(Long::valueOf).toList());
    }

    @SuppressWarnings("unchecked")
    private static List<String> valores(HttpServletRequest peticion, MethodParameter parametro) {
        var ruta = parametro.getParameterAnnotation(PathVariable.class);
        if (ruta != null) {
            var variables = (Map<String, String>) peticion.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE);
            String valor = variables.get(ruta.value().isEmpty() ? nombre(parametro) : ruta.value());
            return valor == null ? List.of() : List.of(valor);
        }
        var consulta = parametro.getParameterAnnotation(RequestParam.class);
        return parametros(peticion, consulta == null || consulta.value().isEmpty()
                ? nombre(parametro) : consulta.value());
    }

    private static String nombre(MethodParameter parametro) {
        return parametro.getParameter().getName();
    }

    private static List<String> parametros(HttpServletRequest peticion, String nombre) {
        String[] valores = peticion.getParameterValues(nombre);
        if (valores == null) return List.of();
        var todos = new ArrayList<String>();
        for (String valor : valores) {
            Arrays.stream(valor.split(",")).map(String::strip).filter(v -> !v.isEmpty()).forEach(todos::add);
        }
        return todos;
    }
}
