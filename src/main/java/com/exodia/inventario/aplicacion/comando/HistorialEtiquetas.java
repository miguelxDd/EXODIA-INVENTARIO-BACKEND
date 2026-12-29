package com.exodia.inventario.aplicacion.comando;

import com.exodia.inventario.domain.enums.RecursoBodega;
import com.exodia.inventario.domain.enums.MotivoReemplazo;
import com.exodia.inventario.domain.enums.TipoEtiquetado;
import com.exodia.inventario.domain.modelo.catalogo.Ubicacion;
import com.exodia.inventario.domain.modelo.estructura.EtiquetaReemplazada;
import com.exodia.inventario.domain.modelo.estructura.NodoEstructura;
import com.exodia.inventario.exception.EtiquetaReemplazadaException;
import com.exodia.inventario.repository.catalogo.EtiquetaReemplazadaRepository;
import com.exodia.inventario.repository.estructura.NodoEstructuraRepository;
import com.exodia.inventario.repository.catalogo.UbicacionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Optional;

/** Códigos que dejaron de estar impresos: se recuerdan para que no vuelvan a resolver ni a reutilizarse. */
@Component
@RequiredArgsConstructor
public class HistorialEtiquetas {

    private final com.exodia.inventario.aplicacion.acceso.AlcanceBodegas alcanceBodegas;
    private final EtiquetaReemplazadaRepository repository;
    private final UbicacionRepository ubicaciones;
    private final NodoEstructuraRepository nodos;

    public EtiquetaReemplazada registrar(Long empresaId, TipoEtiquetado tipo, Long referenciaId, String anterior,
                                         String nuevo, MotivoReemplazo motivo, String comentarios) {
        return repository.save(EtiquetaReemplazada.builder()
                .empresaId(empresaId).tipo(tipo).referenciaId(referenciaId)
                .codigoAnterior(anterior).codigoNuevo(nuevo).motivo(motivo).comentarios(comentarios)
                .build());
    }

    /** Vacío si nunca se reemplazó o si algo activo lo lleva hoy impreso. */
    public Optional<EtiquetaReemplazada> reemplazo(Long empresaId, String codigo) {
        if (codigo == null || codigo.isBlank()) {
            return Optional.empty();
        }
        String limpio = codigo.strip();
        return repository.findFirstByEmpresaIdAndCodigoAnteriorOrderByIdDesc(empresaId, limpio)
                .filter(r -> !enUso(empresaId, limpio, r));
    }

    public void exigirVigente(Long empresaId, String codigo) {
        reemplazo(empresaId, codigo).ifPresent(r -> {
            alcanceBodegas.exigir(empresaId, r.getTipo() == TipoEtiquetado.NODO
                    ? RecursoBodega.NODO : RecursoBodega.UBICACION, r.getReferenciaId());
            throw new EtiquetaReemplazadaException(actual(empresaId, r));
        });
    }

    private String actual(Long empresaId, EtiquetaReemplazada r) {
        Optional<String> impreso = r.getTipo() == TipoEtiquetado.NODO
                ? nodos.findByIdAndEmpresaId(r.getReferenciaId(), empresaId).map(n -> n.getCodigoBarras())
                : ubicaciones.findById(r.getReferenciaId()).map(Ubicacion::getCodigoBarras);
        return impreso.orElse(r.getCodigoNuevo());
    }

    private boolean enUso(Long empresaId, String codigo, EtiquetaReemplazada r) {
        boolean ubicacion = ubicaciones.findByBodegaEmpresaIdAndCodigoBarrasOrderById(empresaId, codigo).stream()
                .anyMatch(u -> Boolean.TRUE.equals(u.getActivo()));
        boolean nodo = nodos.findByEmpresaIdAndCodigoBarras(empresaId, codigo)
                .filter(n -> Boolean.TRUE.equals(n.getActivo())).isPresent();
        boolean comoCodigo = ubicaciones.existsByBodegaEmpresaIdAndCodigoAndCodigoBarrasIsNullAndIdNot(empresaId,
                codigo, r.getTipo() == TipoEtiquetado.UBICACION ? r.getReferenciaId() : -1L);
        return ubicacion || nodo || comoCodigo;
    }
}
