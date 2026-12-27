package com.exodia.inventario.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Collections;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * El nombre es {@code pagina} y {@code tamanio}; {@code page}, {@code size} y {@code tamano}, que ya usan
 * Reportes y pantallas anteriores, siguen valiendo en todas las listas.
 */
@Component
public class PaginacionAliasFilter extends OncePerRequestFilter {

    private static final List<List<String>> SINONIMOS = List.of(
            List.of("pagina", "page"),
            List.of("tamanio", "size", "tamano"));

    @Override
    protected void doFilterInternal(HttpServletRequest peticion, HttpServletResponse respuesta, FilterChain cadena)
            throws ServletException, IOException {
        Map<String, String[]> parametros = new LinkedHashMap<>(peticion.getParameterMap());
        for (List<String> nombres : SINONIMOS) {
            nombres.stream().map(parametros::get).filter(java.util.Objects::nonNull).findFirst()
                    .ifPresent(valor -> nombres.forEach(n -> parametros.putIfAbsent(n, valor)));
        }
        if (parametros.size() == peticion.getParameterMap().size()) {
            cadena.doFilter(peticion, respuesta);
            return;
        }
        cadena.doFilter(new HttpServletRequestWrapper(peticion) {
            @Override
            public String getParameter(String nombre) {
                String[] valores = parametros.get(nombre);
                return valores == null || valores.length == 0 ? null : valores[0];
            }

            @Override
            public String[] getParameterValues(String nombre) {
                return parametros.get(nombre);
            }

            @Override
            public Map<String, String[]> getParameterMap() {
                return Collections.unmodifiableMap(parametros);
            }

            @Override
            public Enumeration<String> getParameterNames() {
                return Collections.enumeration(parametros.keySet());
            }
        }, respuesta);
    }
}
