package com.exodia.inventario.aplicacion.comando;

import com.exodia.inventario.exception.NodosFaltantesException;
import com.exodia.inventario.interfaz.dto.response.NodoPorCrearResponse;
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

import java.util.ArrayList;
import java.util.List;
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

    /** Devuelve el nodo más profundo de la ruta en texto; solo crea los que falten si se pide. */
    public Optional<NodoEstructura> resolverRuta(Bodega bodega, Ubicacion ubicacion, boolean crearNodos) {
        List<Paso> pasos = pasos(ubicacion);
        if (!crearNodos) {
            List<NodoPorCrearResponse> faltantes = faltantes(bodega, pasos);
            if (!faltantes.isEmpty()) {
                throw new NodosFaltantesException(faltantes);
            }
        }
        NodoEstructura actual = null;
        for (Paso paso : pasos) {
            actual = fabrica.obtenerOCrear(bodega, actual, paso.tipo(), paso.segmento(), paso.valor());
        }
        return Optional.ofNullable(actual);
    }

    public List<NodoPorCrearResponse> nodosPorCrear(Bodega bodega, Ubicacion ubicacion) {
        return faltantes(bodega, pasos(ubicacion));
    }

    /** El nodo más profundo de la ruta que ya existe. */
    public Optional<NodoEstructura> nodoExistente(Bodega bodega, Ubicacion ubicacion) {
        String codigo = null;
        NodoEstructura ultimo = null;
        for (Paso paso : pasos(ubicacion)) {
            codigo = estrategia.codigoCompleto(codigo, paso.segmento());
            var nodo = activo(bodega, codigo, paso.tipo());
            if (nodo.isEmpty()) break;
            ultimo = nodo.get();
        }
        return Optional.ofNullable(ultimo);
    }

    private record Paso(TipoNodo tipo, String segmento, String valor) {
    }

    /** Un nivel que la política no admite bajo el anterior corta la ruta y su texto queda como llegó. */
    private List<Paso> pasos(Ubicacion ubicacion) {
        List<Paso> pasos = new ArrayList<>();
        for (TipoNodo tipo : TipoNodo.values()) {
            String valor = texto(ubicacion, tipo);
            if (valor == null || valor.isBlank()) {
                continue;
            }
            if (!politica.permite(pasos.isEmpty() ? null : pasos.getLast().tipo(), tipo)) {
                break;
            }
            try {
                pasos.add(new Paso(tipo, estrategia.segmento(tipo, valor), valor.strip()));
            } catch (IllegalArgumentException e) {
                // Un texto sin letras ni números no describe ningún nodo.
            }
        }
        return pasos;
    }

    private List<NodoPorCrearResponse> faltantes(Bodega bodega, List<Paso> pasos) {
        List<NodoPorCrearResponse> faltantes = new ArrayList<>();
        String codigo = null;
        for (Paso paso : pasos) {
            codigo = estrategia.codigoCompleto(codigo, paso.segmento());
            if (activo(bodega, codigo, paso.tipo()).isEmpty()) {
                faltantes.add(new NodoPorCrearResponse(paso.tipo().name(), codigo, paso.segmento()));
            }
        }
        return faltantes;
    }

    private Optional<NodoEstructura> activo(Bodega bodega, String codigo, TipoNodo tipo) {
        return nodoRepository.findByEmpresaIdAndBodegaIdAndCodigo(bodega.getEmpresa().getId(), bodega.getId(), codigo)
                .filter(n -> n.getTipo() == tipo && Boolean.TRUE.equals(n.getActivo()));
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
