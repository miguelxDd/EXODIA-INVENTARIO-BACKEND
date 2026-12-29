package com.exodia.inventario.aplicacion.comando;

import com.exodia.inventario.domain.modelo.catalogo.Ubicacion;
import com.exodia.inventario.exception.EntidadNoEncontradaException;
import com.exodia.inventario.exception.OperacionInvalidaException;
import com.exodia.inventario.interfaz.dto.request.MoverContenedorRequest;
import com.exodia.inventario.interfaz.dto.request.MoverEnBloqueRequest;
import com.exodia.inventario.interfaz.dto.response.MovimientoBloqueResponse;
import com.exodia.inventario.repository.catalogo.UbicacionRepository;
import com.exodia.inventario.repository.contenedor.ContenedorRepository;
import com.exodia.inventario.repository.contenedor.LoteRepository;
import com.exodia.inventario.repository.contenedor.SeleccionContenedorRepository;
import com.exodia.inventario.repository.recepcion.RecepcionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

/** Todo o nada: un contenedor que no se puede mover deshace los demás. */
@Service
@RequiredArgsConstructor
public class MovimientoBloqueService {

    private static final int MAXIMO = 500;

    private final MovimientoContenedorService movimientos;
    private final UbicacionRepository ubicaciones;
    private final LoteRepository lotes;
    private final RecepcionRepository recepciones;
    private final ContenedorRepository contenedores;
    private final SeleccionContenedorRepository seleccion;

    @Transactional
    public MovimientoBloqueResponse mover(Long empresaId, MoverEnBloqueRequest request) {
        if (Stream.of(request.contenedorIds(), request.loteId(), request.recepcionId())
                .filter(Objects::nonNull).count() != 1) {
            throw new OperacionInvalidaException("Indica solo uno de: contenedorIds, loteId o recepcionId");
        }
        List<Long> ids = seleccionar(empresaId, request);
        if (ids.isEmpty()) {
            throw new OperacionInvalidaException("No hay contenedores que mover a esa ubicación");
        }
        if (ids.size() > MAXIMO) {
            throw new OperacionInvalidaException("El bloque supera " + MAXIMO + " contenedores; dividelo");
        }
        ids.forEach(id -> contenedores.findByIdForUpdate(empresaId, id));
        var destino = new MoverContenedorRequest(request.ubicacionDestinoId(), request.comentarios());
        var hechos = ids.stream().map(id -> movimientos.mover(empresaId, id, destino)).toList();
        return new MovimientoBloqueResponse(hechos.size(), hechos);
    }

    private List<Long> seleccionar(Long empresaId, MoverEnBloqueRequest request) {
        Ubicacion destino = ubicaciones.findById(request.ubicacionDestinoId())
                .filter(u -> u.getBodega().getEmpresa().getId().equals(empresaId))
                .filter(u -> Boolean.TRUE.equals(u.getActivo()))
                .orElseThrow(() -> new EntidadNoEncontradaException("Ubicación", request.ubicacionDestinoId()));
        if (request.contenedorIds() != null) {
            return request.contenedorIds().stream().distinct().sorted().toList();
        }
        Long bodegaId = destino.getBodega().getId();
        if (request.loteId() != null) {
            lotes.findByIdAndEmpresaId(request.loteId(), empresaId)
                    .orElseThrow(() -> new EntidadNoEncontradaException("Lote", request.loteId()));
            return seleccion.idsMoviblesDeLote(empresaId, request.loteId(), bodegaId, destino.getId());
        }
        recepciones.findById(request.recepcionId())
                .filter(r -> r.getEmpresa().getId().equals(empresaId))
                .orElseThrow(() -> new EntidadNoEncontradaException("Recepción", request.recepcionId()));
        return seleccion.idsMoviblesDeRecepcion(empresaId, request.recepcionId(), bodegaId, destino.getId());
    }
}
