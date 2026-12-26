package com.exodia.inventario.interfaz.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "Nodo con sus hijos, para pintar el arbol de la bodega")
public record NodoArbolResponse(
        @Schema(description = "Nodo") NodoResponse nodo,
        @Schema(description = "Ubicaciones activas que cuelgan directamente del nodo") long ubicaciones,
        @Schema(description = "Hijos ordenados por orden y codigo") List<NodoArbolResponse> hijos
) {}
