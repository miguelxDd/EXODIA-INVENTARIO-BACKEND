package com.exodia.inventario.aplicacion.comando;

import com.exodia.inventario.aplicacion.comando.almacen.CambioDeZona;
import com.exodia.inventario.domain.enums.TipoNodo;
import com.exodia.inventario.domain.modelo.estructura.NodoEstructura;
import com.exodia.inventario.domain.modelo.catalogo.Ubicacion;
import com.exodia.inventario.exception.OperacionInvalidaException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/** Vacía los campos pedidos; vaciar un nivel de la ruta vacía también los que cuelgan de él. */
@Component
@RequiredArgsConstructor
public class VaciadoUbicacion {

    private static final Map<String, Consumer<Ubicacion>> CAMPOS = Map.ofEntries(
            Map.entry("codigoBarras", u -> u.setCodigoBarras(null)),
            Map.entry("zona", u -> u.setZona(null)),
            Map.entry("subzona", u -> u.setSubzona(null)),
            Map.entry("pasillo", u -> u.setPasillo(null)),
            Map.entry("estante", u -> u.setEstante(null)),
            Map.entry("nivel", u -> u.setNivel(null)),
            Map.entry("posicion", u -> u.setPosicion(null)),
            Map.entry("tipoZona", u -> u.setTipoZona(null)),
            Map.entry("ambiente", u -> u.setAmbiente(null)),
            Map.entry("anchoCm", u -> u.setAnchoCm(null)),
            Map.entry("altoCm", u -> u.setAltoCm(null)),
            Map.entry("profundidadCm", u -> u.setProfundidadCm(null)),
            Map.entry("volumenMaximoM3", u -> u.setVolumenMaximoM3(null)),
            Map.entry("pesoMaximoKg", u -> u.setPesoMaximoKg(null)),
            Map.entry("maximoContenedores", u -> u.setMaximoContenedores(null)),
            Map.entry("nodoId", u -> u.setNodo(null)));

    private static final Map<String, TipoNodo> NIVELES = Map.of("zona", TipoNodo.ZONA, "pasillo", TipoNodo.PASILLO,
            "estante", TipoNodo.ESTANTE, "nivel", TipoNodo.NIVEL);

    private final CambioDeZona cambioDeZona;

    public void vaciar(Ubicacion ubicacion, Set<String> pedidos) {
        if (pedidos == null || pedidos.isEmpty()) {
            return;
        }
        var campos = new LinkedHashSet<String>();
        for (String campo : pedidos) {
            if (!CAMPOS.containsKey(campo)) {
                throw new OperacionInvalidaException("No se puede vaciar el campo " + campo);
            }
            campos.add(campo);
            TipoNodo nivel = campo.equals("nodoId") ? TipoNodo.ZONA : NIVELES.get(campo);
            if (nivel != null) {
                NIVELES.forEach((nombre, tipo) -> {
                    if (tipo.ordinal() >= nivel.ordinal()) campos.add(nombre);
                });
            }
        }
        if (campos.contains("tipoZona")) {
            cambioDeZona.exigirPosible(ubicacion, null);
        }
        NodoEstructura nodo = ubicacion.getNodo();
        while (nodo != null && vaciado(campos, nodo.getTipo())) {
            nodo = nodo.getPadre();
        }
        ubicacion.setNodo(nodo);
        campos.forEach(c -> CAMPOS.get(c).accept(ubicacion));
    }

    private static boolean vaciado(Set<String> campos, TipoNodo tipo) {
        return campos.stream().anyMatch(c -> NIVELES.get(c) == tipo);
    }
}
