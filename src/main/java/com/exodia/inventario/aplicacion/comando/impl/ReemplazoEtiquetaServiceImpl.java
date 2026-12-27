package com.exodia.inventario.aplicacion.comando.impl;

import com.exodia.inventario.aplicacion.comando.HistorialEtiquetas;
import com.exodia.inventario.aplicacion.comando.ReemplazoEtiquetaService;
import com.exodia.inventario.aplicacion.comando.VerificadorCodigoLibre;
import com.exodia.inventario.domain.enums.TipoEtiquetado;
import com.exodia.inventario.domain.modelo.catalogo.Ubicacion;
import com.exodia.inventario.domain.modelo.estructura.NodoEstructura;
import com.exodia.inventario.exception.EntidadNoEncontradaException;
import com.exodia.inventario.exception.EstructuraConflictoException;
import com.exodia.inventario.exception.OperacionInvalidaException;
import com.exodia.inventario.interfaz.dto.request.ReemplazarEtiquetaRequest;
import com.exodia.inventario.interfaz.dto.response.EtiquetaReemplazoResponse;
import com.exodia.inventario.interfaz.mapper.EtiquetaReemplazoMapper;
import com.exodia.inventario.repository.catalogo.EtiquetaReemplazadaRepository;
import com.exodia.inventario.repository.estructura.NodoEstructuraRepository;
import com.exodia.inventario.repository.catalogo.UbicacionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.function.Consumer;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class ReemplazoEtiquetaServiceImpl implements ReemplazoEtiquetaService {

    private static final Pattern VERSION = Pattern.compile("-R\\d+$");

    private final UbicacionRepository ubicaciones;
    private final NodoEstructuraRepository nodos;
    private final EtiquetaReemplazadaRepository repository;
    private final HistorialEtiquetas historial;
    private final VerificadorCodigoLibre verificador;
    private final EtiquetaReemplazoMapper mapper;

    private record Etiquetado(String impreso, Consumer<String> imprimir) {
    }

    @Override
    @Transactional
    public EtiquetaReemplazoResponse reemplazar(Long empresaId, TipoEtiquetado tipo, Long id,
                                                ReemplazarEtiquetaRequest request) {
        Etiquetado etiquetado = buscar(empresaId, tipo, id);
        String nuevo = request.codigoNuevo() == null || request.codigoNuevo().isBlank()
                ? siguiente(empresaId, etiquetado.impreso()) : request.codigoNuevo().strip();
        if (nuevo.equals(etiquetado.impreso())) {
            throw new OperacionInvalidaException("El codigo nuevo es el que ya esta impreso");
        }
        if (!libre(empresaId, nuevo)) {
            throw new EstructuraConflictoException("El codigo " + nuevo + " ya esta en uso o fue reemplazado");
        }
        etiquetado.imprimir().accept(nuevo);
        return mapper.toResponse(historial.registrar(empresaId, tipo, id, etiquetado.impreso(), nuevo,
                request.motivo(), request.comentarios()));
    }

    @Override
    @Transactional(readOnly = true)
    public List<EtiquetaReemplazoResponse> historial(Long empresaId, TipoEtiquetado tipo, Long id) {
        buscar(empresaId, tipo, id);
        return repository.findByEmpresaIdAndTipoAndReferenciaIdOrderByIdDesc(empresaId, tipo, id).stream()
                .map(mapper::toResponse).toList();
    }

    private Etiquetado buscar(Long empresaId, TipoEtiquetado tipo, Long id) {
        if (tipo == TipoEtiquetado.NODO) {
            NodoEstructura nodo = nodos.findByIdAndEmpresaId(id, empresaId)
                    .filter(n -> Boolean.TRUE.equals(n.getActivo()))
                    .orElseThrow(() -> new EntidadNoEncontradaException("Nodo de estructura", id));
            return new Etiquetado(nodo.getCodigoBarras(), nodo::setCodigoBarras);
        }
        Ubicacion ubicacion = ubicaciones.findById(id)
                .filter(u -> u.getBodega().getEmpresa().getId().equals(empresaId))
                .filter(u -> Boolean.TRUE.equals(u.getActivo()))
                .orElseThrow(() -> new EntidadNoEncontradaException("Ubicacion", id));
        String impreso = ubicacion.getCodigoBarras() == null || ubicacion.getCodigoBarras().isBlank()
                ? ubicacion.getCodigo() : ubicacion.getCodigoBarras();
        return new Etiquetado(impreso, ubicacion::setCodigoBarras);
    }

    private String siguiente(Long empresaId, String actual) {
        String base = VERSION.matcher(actual).replaceFirst("");
        for (int n = 2; n < 1000; n++) {
            String candidato = base + "-R" + n;
            if (candidato.length() > 100) {
                break;
            }
            if (libre(empresaId, candidato)) {
                return candidato;
            }
        }
        throw new OperacionInvalidaException("No se pudo generar un codigo nuevo: indicalo");
    }

    private boolean libre(Long empresaId, String codigo) {
        return repository.findFirstByEmpresaIdAndCodigoAnteriorOrderByIdDesc(empresaId, codigo).isEmpty()
                && verificador.libre(empresaId, codigo);
    }
}
