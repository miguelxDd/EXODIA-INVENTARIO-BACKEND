package com.exodia.inventario.aplicacion.comando;

import com.exodia.inventario.domain.enums.TipoNodo;
import com.exodia.inventario.domain.modelo.catalogo.Bodega;
import com.exodia.inventario.domain.modelo.catalogo.Ubicacion;
import com.exodia.inventario.domain.modelo.estructura.NodoEstructura;
import com.exodia.inventario.domain.politica.EstrategiaCodigoEstructura;
import com.exodia.inventario.domain.politica.PoliticaJerarquiaEstructura;
import com.exodia.inventario.domain.servicio.RutaEstructura;
import com.exodia.inventario.exception.EntidadNoEncontradaException;
import com.exodia.inventario.exception.OperacionInvalidaException;
import com.exodia.inventario.repository.estructura.NodoEstructuraRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Optional;

/** Une cada ubicación con su nodo y mantiene derivadas las columnas de texto zona, pasillo, estante y nivel. */
@Component
@RequiredArgsConstructor
public class UbicacionNodoAsignador {

    private final NodoEstructuraRepository nodoRepository;
    private final FabricaNodos fabrica;
    private final PoliticaJerarquiaEstructura politica;
    private final EstrategiaCodigoEstructura estrategia;

    public NodoEstructura nodoDeBodega(Long empresaId, Bodega bodega, Long nodoId) {
        NodoEstructura nodo = nodoRepository.findByIdAndEmpresaId(nodoId, empresaId)
                .filter(n -> Boolean.TRUE.equals(n.getActivo()))
                .orElseThrow(() -> new EntidadNoEncontradaException("Nodo de estructura", nodoId));
        if (!nodo.getBodega().getId().equals(bodega.getId())) {
            throw new OperacionInvalidaException("El nodo " + nodo.getCodigo() + " es de otra bodega");
        }
        return nodo;
    }

    public void asignar(Ubicacion ubicacion, NodoEstructura nodo) {
        ubicacion.setNodo(nodo);
        for (NodoEstructura n : RutaEstructura.cadena(nodo)) {
            String valor = estrategia.valor(n.getTipo(), n.getSegmento());
            switch (n.getTipo()) {
                case ZONA -> ubicacion.setZona(valor);
                case PASILLO -> ubicacion.setPasillo(valor);
                case ESTANTE -> ubicacion.setEstante(valor);
                case NIVEL -> ubicacion.setNivel(valor);
            }
        }
    }

    /**
     * Busca o crea los nodos de la ruta en texto, de zona a nivel, y devuelve el más profundo.
     * Un nivel que la política no admite bajo el anterior corta la ruta y su texto queda como llegó.
     */
    public Optional<NodoEstructura> resolverRuta(Bodega bodega, Ubicacion ubicacion) {
        NodoEstructura actual = null;
        for (TipoNodo tipo : TipoNodo.values()) {
            String valor = texto(ubicacion, tipo);
            if (valor == null || valor.isBlank()) {
                continue;
            }
            if (!politica.permite(actual == null ? null : actual.getTipo(), tipo)) {
                break;
            }
            String segmento;
            try {
                segmento = estrategia.segmento(tipo, valor);
            } catch (IllegalArgumentException e) {
                continue;
            }
            actual = fabrica.obtenerOCrear(bodega, actual, tipo, segmento, valor.strip());
        }
        return Optional.ofNullable(actual);
    }

    public boolean tieneRutaEnTexto(Ubicacion ubicacion) {
        for (TipoNodo tipo : TipoNodo.values()) {
            String valor = texto(ubicacion, tipo);
            if (valor != null && !valor.isBlank()) {
                return true;
            }
        }
        return false;
    }

    private String texto(Ubicacion ubicacion, TipoNodo tipo) {
        return switch (tipo) {
            case ZONA -> ubicacion.getZona();
            case PASILLO -> ubicacion.getPasillo();
            case ESTANTE -> ubicacion.getEstante();
            case NIVEL -> ubicacion.getNivel();
        };
    }
}
