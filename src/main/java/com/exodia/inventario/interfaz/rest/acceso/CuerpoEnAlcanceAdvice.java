package com.exodia.inventario.interfaz.rest.acceso;

import com.exodia.inventario.aplicacion.acceso.AlcanceBodegas;
import com.exodia.inventario.aplicacion.acceso.EnAlcance;
import com.exodia.inventario.domain.enums.RecursoBodega;
import com.exodia.sesion.Sesion;
import lombok.RequiredArgsConstructor;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpInputMessage;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.RequestBodyAdviceAdapter;

import java.lang.reflect.RecordComponent;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Recorre el cuerpo y exige el alcance de cada componente marcado con {@link EnAlcance}. */
@ControllerAdvice
@RequiredArgsConstructor
public class CuerpoEnAlcanceAdvice extends RequestBodyAdviceAdapter {

    private final AlcanceBodegas alcance;

    @Override
    public boolean supports(MethodParameter parametro, Type tipo,
                            Class<? extends HttpMessageConverter<?>> conversor) {
        return true;
    }

    @Override
    public Object afterBodyRead(Object cuerpo, HttpInputMessage entrada, MethodParameter parametro, Type tipo,
                                Class<? extends HttpMessageConverter<?>> conversor) {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof Sesion sesion) {
            var referencias = new EnumMap<RecursoBodega, List<Object>>(RecursoBodega.class);
            recoger(cuerpo, referencias);
            referencias.forEach((recurso, valores) -> alcance.exigirTodos(sesion.empresaId(), recurso, valores));
        }
        return cuerpo;
    }

    private static void recoger(Object objeto, Map<RecursoBodega, List<Object>> referencias) {
        if (objeto instanceof Collection<?> lista) {
            lista.forEach(o -> recoger(o, referencias));
            return;
        }
        if (objeto == null || !objeto.getClass().isRecord()) return;
        for (RecordComponent componente : objeto.getClass().getRecordComponents()) {
            Object valor = leer(objeto, componente);
            var marca = componente.getAnnotation(EnAlcance.class);
            if (marca == null) {
                recoger(valor, referencias);
            } else if (valor != null) {
                var destino = referencias.computeIfAbsent(marca.value(), r -> new ArrayList<>());
                if (valor instanceof Collection<?> varios) destino.addAll(varios);
                else destino.add(valor instanceof String texto ? texto.strip() : valor);
            }
        }
    }

    private static Object leer(Object objeto, RecordComponent componente) {
        try {
            return componente.getAccessor().invoke(objeto);
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
