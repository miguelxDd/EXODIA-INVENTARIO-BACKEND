package com.exodia.inventario.exception;

import com.exodia.inventario.interfaz.dto.response.NodoPorCrearResponse;
import lombok.Getter;

import java.util.List;
import java.util.stream.Collectors;

@Getter
public class NodosFaltantesException extends InventarioException {

    private final transient List<NodoPorCrearResponse> nodos;

    public NodosFaltantesException(List<NodoPorCrearResponse> nodos) {
        super("INV-040", 422, "La ruta crearía nodos nuevos ("
                + nodos.stream().map(NodoPorCrearResponse::codigo).collect(Collectors.joining(", "))
                + "); confírmalo con crearNodos o corrige la ruta");
        this.nodos = nodos;
    }
}
