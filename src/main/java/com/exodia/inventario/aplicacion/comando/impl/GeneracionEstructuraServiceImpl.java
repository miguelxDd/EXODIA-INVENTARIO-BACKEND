package com.exodia.inventario.aplicacion.comando.impl;

import com.exodia.inventario.domain.servicio.CodigosImpresos;
import com.exodia.inventario.aplicacion.comando.FabricaNodos;
import com.exodia.inventario.aplicacion.comando.GeneracionEstructuraService;
import com.exodia.inventario.aplicacion.comando.UbicacionNodoAsignador;
import com.exodia.inventario.domain.enums.TipoNodo;
import com.exodia.inventario.domain.enums.TipoUbicacion;
import com.exodia.inventario.domain.enums.TipoZona;
import com.exodia.inventario.domain.modelo.catalogo.Bodega;
import com.exodia.inventario.domain.modelo.catalogo.Ubicacion;
import com.exodia.inventario.domain.modelo.estructura.NodoEstructura;
import com.exodia.inventario.domain.politica.EstrategiaCodigoEstructura;
import com.exodia.inventario.domain.politica.PoliticaJerarquiaEstructura;
import com.exodia.inventario.exception.EntidadNoEncontradaException;
import com.exodia.inventario.exception.EstructuraConflictoException;
import com.exodia.inventario.exception.OperacionInvalidaException;
import com.exodia.inventario.interfaz.dto.request.GenerarEstructuraRequest;
import com.exodia.inventario.interfaz.dto.request.GenerarEstructuraRequest.Nivel;
import com.exodia.inventario.interfaz.dto.request.GenerarEstructuraRequest.Ubicaciones;
import com.exodia.inventario.interfaz.dto.response.GeneracionEstructuraResponse;
import com.exodia.inventario.interfaz.dto.response.GeneracionEstructuraResponse.Detalle;
import com.exodia.inventario.repository.catalogo.BodegaRepository;
import com.exodia.inventario.repository.catalogo.UbicacionRepository;
import com.exodia.inventario.repository.estructura.NodoEstructuraRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import static com.exodia.inventario.util.InventarioConstantes.MAX_ELEMENTOS_GENERACION;

@Service
@RequiredArgsConstructor
public class GeneracionEstructuraServiceImpl implements GeneracionEstructuraService {

    private static final int MUESTRA = 20;
    private static final int MAX_CODIGO_UBICACION = 50;

    private final BodegaRepository bodegaRepository;
    private final NodoEstructuraRepository nodoRepository;
    private final UbicacionRepository ubicacionRepository;
    private final FabricaNodos fabrica;
    private final UbicacionNodoAsignador asignador;
    private final PoliticaJerarquiaEstructura politica;
    private final EstrategiaCodigoEstructura estrategia;
    private final com.exodia.inventario.aplicacion.comando.almacen.CatalogoTiposAlmacen catalogo;

    private record Elemento(NodoEstructura nodo, String codigo) {
    }

    @Override
    @Transactional
    public GeneracionEstructuraResponse generar(Long empresaId, Long bodegaId, GenerarEstructuraRequest request) {
        Bodega bodega = bodegaRepository.findById(bodegaId)
                .filter(b -> b.getEmpresa().getId().equals(empresaId))
                .filter(b -> Boolean.TRUE.equals(b.getActivo()))
                .orElseThrow(() -> new EntidadNoEncontradaException("Bodega", bodegaId));
        NodoEstructura raiz = null;
        if (request.padreId() != null) {
            raiz = nodoRepository.findByIdAndEmpresaId(request.padreId(), empresaId)
                    .filter(n -> Boolean.TRUE.equals(n.getActivo()))
                    .orElseThrow(() -> new EntidadNoEncontradaException("Nodo de estructura", request.padreId()));
            if (!raiz.getBodega().getId().equals(bodegaId)) {
                throw new OperacionInvalidaException("El nodo padre es de otra bodega");
            }
        }
        validarJerarquia(raiz, request.niveles());
        validarTope(request);
        if (!simular(request)) {
            fabrica.bloquear(bodegaId);
        }

        Map<String, TipoNodo> existentes = nodoRepository.findByEmpresaIdAndBodegaId(empresaId, bodegaId).stream()
                .collect(Collectors.toMap(NodoEstructura::getCodigo, NodoEstructura::getTipo));
        boolean simular = simular(request);
        Contador contador = new Contador();
        List<Elemento> actuales = List.of(new Elemento(raiz, raiz == null ? null : raiz.getCodigo()));
        for (Nivel nivel : request.niveles()) {
            actuales = generarNivel(bodega, nivel, actuales, existentes, simular, contador);
        }
        if (request.ubicaciones() != null) {
            generarUbicaciones(bodega, request.ubicaciones(), actuales, simular, contador);
        }
        return contador.respuesta(simular);
    }

    private boolean simular(GenerarEstructuraRequest request) {
        return Boolean.TRUE.equals(request.simular());
    }

    private List<Elemento> generarNivel(Bodega bodega, Nivel nivel, List<Elemento> padres,
                                        Map<String, TipoNodo> existentes, boolean simular, Contador contador) {
        int desde = nivel.desde() == null ? 1 : nivel.desde();
        int digitos = nivel.digitos() == null ? 2 : nivel.digitos();
        List<Elemento> generados = new ArrayList<>();
        for (Elemento padre : padres) {
            for (int i = 0; i < nivel.cantidad(); i++) {
                String segmento = segmentoNumerado(nivel.tipo(), nivel.prefijo(), desde + i, digitos);
                String codigo = estrategia.codigoCompleto(padre.codigo(), segmento);
                TipoNodo tipoExistente = existentes.get(codigo);
                if (tipoExistente != null && tipoExistente != nivel.tipo()) {
                    throw new EstructuraConflictoException("El código " + codigo + " ya es de un nodo "
                            + tipoExistente.name().toLowerCase());
                }
                NodoEstructura nodo = simular ? null
                        : fabrica.obtenerOCrear(bodega, padre.nodo(), nivel.tipo(), segmento, segmento);
                contador.contar(nivel.tipo().name(), tipoExistente != null, codigo);
                generados.add(new Elemento(nodo, codigo));
            }
        }
        return generados;
    }

    private void generarUbicaciones(Bodega bodega, Ubicaciones patron, List<Elemento> hojas, boolean simular,
                                    Contador contador) {
        TipoUbicacion tipo = parsear(patron.tipoUbicacion(), TipoUbicacion::valueOf, TipoUbicacion.GENERAL);
        TipoZona tipoZona = parsear(patron.tipoZona(), TipoZona::valueOf, null);
        catalogo.exigirDisponible(bodega.getEmpresa().getId(), tipo);
        catalogo.exigirDisponible(bodega.getEmpresa().getId(), tipoZona);
        Set<String> codigos = new HashSet<>(ubicacionRepository.codigosDeBodega(bodega.getId()));
        int desde = patron.desde() == null ? 1 : patron.desde();
        int digitos = patron.digitos() == null ? 2 : patron.digitos();
        String prefijo = patron.prefijo() == null ? "" : patron.prefijo().toUpperCase();
        for (Elemento hoja : hojas) {
            for (int i = 0; i < patron.cantidad(); i++) {
                String posicion = prefijo + String.format("%0" + digitos + "d", desde + i);
                String codigo = hoja.codigo() + "-" + posicion;
                if (codigo.length() > MAX_CODIGO_UBICACION) {
                    throw new OperacionInvalidaException("El código de ubicación " + codigo + " supera "
                            + MAX_CODIGO_UBICACION + " caracteres");
                }
                boolean existe = codigos.contains(codigo);
                if (!simular && !existe) {
                    Ubicacion ubicacion = Ubicacion.builder().bodega(bodega).codigo(codigo).nombre(codigo)
                            .codigoBarras(CodigosImpresos.enBodega(bodega.getCodigo(), codigo)).tipoUbicacion(tipo).tipoZona(tipoZona)
                            .ambiente(patron.ambiente()).posicion(posicion).build();
                    asignador.asignar(ubicacion, hoja.nodo());
                    ubicacionRepository.save(ubicacion);
                }
                contador.contar("UBICACION", existe, codigo);
            }
        }
    }

    private void validarJerarquia(NodoEstructura raiz, List<Nivel> niveles) {
        TipoNodo padre = raiz == null ? null : raiz.getTipo();
        for (Nivel nivel : niveles) {
            if (!politica.permite(padre, nivel.tipo())) {
                throw new OperacionInvalidaException(nivel.tipo().getEtiqueta() + " no puede colgar de "
                        + (padre == null ? "la raíz de la bodega" : padre.getEtiqueta().toLowerCase())
                        + "; admite: " + politica.hijosPermitidos(padre));
            }
            padre = nivel.tipo();
        }
    }

    private void validarTope(GenerarEstructuraRequest request) {
        long porNivel = 1;
        long total = 0;
        for (Nivel nivel : request.niveles()) {
            porNivel *= nivel.cantidad();
            total += porNivel;
            if (total > MAX_ELEMENTOS_GENERACION) break;
        }
        if (request.ubicaciones() != null) {
            total += porNivel * request.ubicaciones().cantidad();
        }
        if (total > MAX_ELEMENTOS_GENERACION) {
            throw new OperacionInvalidaException("El plan supera el tope de " + MAX_ELEMENTOS_GENERACION
                    + " elementos por llamada; dividelo por zonas");
        }
    }

    private String segmentoNumerado(TipoNodo tipo, String prefijo, int numero, int digitos) {
        try {
            return estrategia.segmentoNumerado(tipo, prefijo, numero, digitos);
        } catch (IllegalArgumentException e) {
            throw new OperacionInvalidaException(e.getMessage());
        }
    }

    private <T> T parsear(String valor, Function<String, T> conversor, T porDefecto) {
        if (valor == null || valor.isBlank()) return porDefecto;
        try {
            return conversor.apply(valor.strip());
        } catch (IllegalArgumentException e) {
            throw new OperacionInvalidaException("Valor no admitido: " + valor);
        }
    }

    private static final class Contador {
        private final Map<String, long[]> porTipo = new java.util.LinkedHashMap<>();
        private final List<String> muestra = new ArrayList<>();
        private long creados;
        private long existentes;

        void contar(String tipo, boolean existe, String codigo) {
            long[] c = porTipo.computeIfAbsent(tipo, k -> new long[2]);
            if (existe) {
                c[1]++;
                existentes++;
            } else {
                c[0]++;
                creados++;
            }
            if (muestra.size() < MUESTRA) muestra.add(codigo);
        }

        GeneracionEstructuraResponse respuesta(boolean simulada) {
            List<Detalle> detalle = porTipo.entrySet().stream()
                    .map(e -> new Detalle(e.getKey(), e.getValue()[0], e.getValue()[1])).toList();
            return new GeneracionEstructuraResponse(simulada, creados + existentes, creados, existentes,
                    detalle, List.copyOf(muestra));
        }
    }
}
